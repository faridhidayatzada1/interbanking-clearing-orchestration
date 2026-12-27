# Köçürmənin bərpası: şəbəkə xətası və restart

> Aşağıdakı kod nümunədir: kompilyasiya olunmayıb və işə salınmayıb.

## 1. Problem

| Hal | Nəticə |
|---|---|
| `callBank` hər dəfə `UUID.randomUUID()` yaradır | Təkrar sorğu yeni əməliyyat sayılır, pul iki dəfə çıxa bilər |
| Refund debit-in `catch` blokundadır | Debit alınmayanda yoxdan pul əlavə olunur, credit alınmayanda refund olmur |
| Refund özü alınmır | Orijinal xəta itir, vəziyyət heç yerdə qalmır |
| Credit timeout olur, refund edilir | Pul iki yerdə qala bilər |

**Qayda:** timeout "uğursuz" demək deyil, "naməlum" deməkdir.

| Bankın cavabı | Davranış |
|---|---|
| `SUCCESS` | Növbəti addım |
| `FAILED` | Rədd məlumdur: debit-də `FAILED`, credit-də refund, refund-da `MANUAL_REVIEW` |
| Timeout, 5xx, digər xəta | Status dəyişmir, **eyni ID** ilə təkrar |
| Cəhdlər bitdi | `MANUAL_REVIEW` |

## 2. Vəziyyətlər

```
DEBIT_PENDING ──> CREDIT_PENDING ──> COMPLETED
      │                 │
      v                 v
    FAILED        REFUND_PENDING ──> REFUNDED

Cəhdlər bitərsə: istənilən PENDING ──> MANUAL_REVIEW
```

Status bankı çağırmazdan **əvvəl** bazaya yazılır.

## 3. Kod

### `TransferStatus.java`

```java
public enum TransferStatus {
    DEBIT_PENDING, CREDIT_PENDING, REFUND_PENDING,
    COMPLETED, REFUNDED, FAILED, MANUAL_REVIEW
}
```

### `Transfer.java`

```java
@Entity
@Table(name = "transfers")
@Getter
@Setter
public class Transfer {

    @Id
    private String id;              // müştərinin Idempotency-Key dəyəri

    private String sourceIban;
    private String targetIban;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private TransferStatus status;

    private int attempts;
    private String lastError;
    private Instant updatedAt;

    @Version
    private Long version;           // eyni sətri iki axının yeniləməsinin qarşısını alır
}
```

Addım ID-ləri `id`-dən törəyir (`id:debit`, `id:credit`, `id:refund`), ona görə ayrıca saxlamağa ehtiyac yoxdur.

### `TransferRepository.java`

```java
public interface TransferRepository extends JpaRepository<Transfer, String> {

    List<Transfer> findByStatusInAndUpdatedAtBefore(Collection<TransferStatus> statuses, Instant before);
}
```

### `BankRejectedException.java`

```java
public class BankRejectedException extends RuntimeException {
    public BankRejectedException(String message) {
        super(message);
    }
}
```

### `TransferService.java`

`transfer` metoduna `@Transactional` qoyulmur: hər `saveAndFlush` ayrıca commit olunmalıdır.

```java
@Slf4j
@Service
@RequiredArgsConstructor
public class TransferService {

    private static final int MAX_ATTEMPTS = 5;

    private final BankClient bankClient;
    private final TransferRepository repository;

    public TransferStatus transfer(String transferId, TransferRequestDto request) {
        Transfer existing = repository.findById(transferId).orElse(null);
        if (existing != null) {
            return existing.getStatus();   // təkrar sorğu: yeni köçürmə başlamır
        }

        Transfer t = new Transfer();
        t.setId(transferId);
        t.setSourceIban(request.getSourceIban());
        t.setTargetIban(request.getTargetIban());
        t.setAmount(request.getAmount());
        t.setStatus(TransferStatus.DEBIT_PENDING);
        return advance(save(t)).getStatus();
    }

    /** Həm ilk icra, həm də bərpa eyni yoldan keçir. */
    public Transfer advance(Transfer t) {
        while (isPending(t.getStatus())) {
            try {
                switch (t.getStatus()) {
                    case DEBIT_PENDING -> {
                        callBank(t.getId() + ":debit", t.getSourceIban(), t.getAmount().negate());
                        t.setStatus(TransferStatus.CREDIT_PENDING);
                    }
                    case CREDIT_PENDING -> {
                        callBank(t.getId() + ":credit", t.getTargetIban(), t.getAmount());
                        t.setStatus(TransferStatus.COMPLETED);
                    }
                    case REFUND_PENDING -> {
                        callBank(t.getId() + ":refund", t.getSourceIban(), t.getAmount());
                        t.setStatus(TransferStatus.REFUNDED);
                    }
                    default -> throw new IllegalStateException("Gözlənilməz status: " + t.getStatus());
                }
                t.setAttempts(0);
                t = save(t);
            } catch (BankRejectedException e) {
                t.setLastError(e.getMessage());
                t.setAttempts(0);
                t.setStatus(switch (t.getStatus()) {
                    case DEBIT_PENDING -> TransferStatus.FAILED;
                    case CREDIT_PENDING -> TransferStatus.REFUND_PENDING;
                    default -> TransferStatus.MANUAL_REVIEW;
                });
                t = save(t);
            } catch (FeignException | UnknownOutcomeException e) {
                log.error("Nəticə naməlumdur: transferId={}, status={}", t.getId(), t.getStatus(), e);
                t.setLastError(e.getClass().getSimpleName());
                t.setAttempts(t.getAttempts() + 1);
                if (t.getAttempts() >= MAX_ATTEMPTS) {
                    log.error("Əl ilə yoxlama lazımdır: transferId={}", t.getId());
                    t.setStatus(TransferStatus.MANUAL_REVIEW);
                }
                return save(t);   // sonrakı cəhdi job edəcək
            }
        }
        return t;
    }

    private boolean isPending(TransferStatus status) {
        return status == TransferStatus.DEBIT_PENDING
                || status == TransferStatus.CREDIT_PENDING
                || status == TransferStatus.REFUND_PENDING;
    }

    private Transfer save(Transfer t) {
        t.setUpdatedAt(Instant.now());
        return repository.saveAndFlush(t);
    }

    private void callBank(String operationId, String iban, BigDecimal amount) {
        BankTransactionDto dto = new BankTransactionDto();
        dto.setIdempotencyId(operationId);
        dto.setIban(iban);
        dto.setAmount(amount);

        TransferResponseDto response = bankClient.transfer(dto);
        if (response != null && TransferResponseDto.SUCCESS.equals(response.getStatus())) {
            return;
        }
        if (response != null && TransferResponseDto.FAILED.equals(response.getStatus())) {
            throw new BankRejectedException(response.getDescription());
        }
        throw new UnknownOutcomeException();
    }
}
```

### `UnknownOutcomeException.java`

```java
public class UnknownOutcomeException extends RuntimeException {
}
```

### `TransferRecoveryJob.java`

```java
@Component
@RequiredArgsConstructor
public class TransferRecoveryJob {

    private final TransferRepository repository;
    private final TransferService transferService;

    @Scheduled(fixedDelay = 10_000)
    public void recover() {
        List<Transfer> stuck = repository.findByStatusInAndUpdatedAtBefore(
                List.of(TransferStatus.DEBIT_PENDING,
                        TransferStatus.CREDIT_PENDING,
                        TransferStatus.REFUND_PENDING),
                Instant.now().minusSeconds(30));
        stuck.forEach(transferService::advance);
    }
}
```

Tətbiq sinfinə `@EnableScheduling` əlavə edin.

### `TransferController.java`

```java
@PutMapping
public TransferStatus transfer(@RequestHeader("Idempotency-Key") String transferId,
                               @RequestBody TransferRequestDto request) {
    return transferService.transfer(transferId, request);
}
```

### `application.yaml`

Feign-in gözləmə müddəti job-un 30 saniyəlik həddindən qısa olmalıdır. `spring:` altına:

```yaml
  cloud:
    openfeign:
      client:
        config:
          bank:
            connect-timeout: 2000
            read-timeout: 5000
```

### `MockBankApi.java`: təkrarı tanımaq

```java
private final Map<String, TransferResponseDto> processed = new ConcurrentHashMap<>();

@PutMapping
public synchronized TransferResponseDto transfer(@RequestBody BankTransactionDto dto) {
    return processed.computeIfAbsent(dto.getIdempotencyId(), id -> apply(dto));
}
// apply(dto): indiki transfer metodunun gövdəsi
```

## 4. Sınaq

1. Mock bankı ayrıca proses kimi 8082 portunda işə salın və əsas tətbiqdə `bank.api.base-url`-i ora yönəldin.
2. Mock-da credit cavabını gecikdirin (read-timeout-dan uzun).
3. Köçürmə göndərin və gözləmə zamanı əsas tətbiqi dayandırın.
4. `transfers` cədvəlində `CREDIT_PENDING` sətrini yoxlayın.
5. Gecikməni götürüb mock-u **yenidən başlatmadan** əsas tətbiqi işə salın.
6. Təxminən 30-40 saniyədən sonra status `COMPLETED` olmalı, pul bir dəfə yazılmalıdır.

Gecikməni götürmək üçün mock-u restart etmək lazım olmasın deyə onu bir flag ilə idarə edin.

## 5. Məhdudiyyətlər

- Mock balansları və emal olunmuş ID-ləri yaddaşda saxlayır. Real bank bunları diskdə saxlamalıdır.
- Bir neçə instansiya işləsə, `@Version` bazada ziddiyyəti tutur, amma eyni sorğunu iki dəfə göndərməyin qarşısını almır. Təhlükəsizlik bankın idempotency yoxlamasına əsaslanır.
- Eyni `Idempotency-Key` fərqli məbləğlə gəlsə, rədd edilməlidir. Nümunədə bu yoxlama yoxdur.
- `MANUAL_REVIEW` üçün xəbərdarlıq mexanizmi yazılmayıb, yalnız log var.
