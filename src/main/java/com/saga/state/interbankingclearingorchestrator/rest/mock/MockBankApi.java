package com.saga.state.interbankingclearingorchestrator.rest.mock;

import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferResponseDto;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@RestController
@RequestMapping("/v1/mock/bank")
public class MockBankApi {

    private final Map<String, Object> accounts =new ConcurrentHashMap<>();
    private final Map<String, TransferResponseDto> processed = new ConcurrentHashMap<>();



    @PostConstruct
    void init(){
        accounts.put("1234", BigDecimal.valueOf(100));
        accounts.put("12345", BigDecimal.valueOf(200));
    }

    @PutMapping
    public synchronized TransferResponseDto transfer(@RequestBody BankTransactionDto dto) {
        TransferResponseDto previous = processed.get(dto.getIdempotencyId());
        BigDecimal balance = (BigDecimal) accounts.get(dto.getIban());
        if (previous != null) {
            log.info("Idempotent call for transfer {}: returning previous response {}", dto.getIdempotencyId(), previous);
            return previous;
        }
        log.info("balance {} for iban {}", balance, dto.getIban());
        if (balance == null) {
            log.info("Transfer failed for IBAN: {}", dto.getIban());
            return TransferResponseDto.builder()
                    .status(TransferResponseDto.FAILED)
                    .description("Account not found")
                    .build();
        }

        BigDecimal newBalance = balance.add(dto.getAmount());

        if (newBalance.signum() < 0) { //debit edirsə, yəni mənfi balans yaranırsa
            return TransferResponseDto.builder()
                    .status(TransferResponseDto.FAILED)
                    .description("Insufficient funds")
                    .build();


        }

        accounts.put(dto.getIban(), newBalance);
        TransferResponseDto ok = response(dto, TransferResponseDto.SUCCESS, "Balance is now " + newBalance);
        processed.put(dto.getIdempotencyId(), ok);   // yalnız uğurlar yadda saxlanır
        return ok;
    }
    private TransferResponseDto response(BankTransactionDto dto, String status, String description) {
        return TransferResponseDto.builder()
                .idempotencyId(dto.getIdempotencyId())
                .status(status)
                .description(description)
                .build();
    }
}
