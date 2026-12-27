package com.saga.state.interbankingclearingorchestrator.service;

import com.saga.state.interbankingclearingorchestrator.domain.Transfer;
import com.saga.state.interbankingclearingorchestrator.errors.ApplicationException;
import com.saga.state.interbankingclearingorchestrator.errors.Errors;
import com.saga.state.interbankingclearingorchestrator.repository.TransferRepository;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

@Slf4j
@Service
public class TransitionServiceImpl implements TransitionService{
    private final TransferRepository transferRepository;
    private final ModelMapper modelMapper;
    private final TransactionTemplate transactionTemplate;
    private final Map<TransitionType, Transition<TransferDto>> transitions;

    public TransitionServiceImpl(TransferRepository transferRepository,
                                 ModelMapper modelMapper,
                                 TransactionTemplate transactionTemplate,
                                 List<Transition<TransferDto>> transitions) {
        this.transferRepository = transferRepository;
        this.modelMapper = modelMapper;
        this.transactionTemplate = transactionTemplate;
        this.transitions = index(transitions);
    }

    /** Hər TransitionType üçün dəqiq bir implementasiya olmalıdır, yoxsa tətbiq start olmur. */
    private static Map<TransitionType, Transition<TransferDto>> index(List<Transition<TransferDto>> beans) {
        Map<TransitionType, Transition<TransferDto>> index = new EnumMap<>(TransitionType.class);
        for (Transition<TransferDto> bean : beans) {
            Transition<TransferDto> previous = index.put(bean.getType(), bean);
            if (previous != null) {
                throw new IllegalStateException("More than one Transition implements " + bean.getType());
            }
        }
        Set<TransitionType> missing = EnumSet.allOf(TransitionType.class);
        missing.removeAll(index.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalStateException("No Transition implementation for " + missing);
        }
        return Collections.unmodifiableMap(index);
    }

    @Override
    public TransferDto apply(Long transferId, TransitionType type) {
        // tx 1: yüklə, bu addıma icazə var, snapshot götür
        TransferDto before = Objects.requireNonNull(transactionTemplate.execute(status -> {
            Transfer transfer = getTransfer(transferId);
            assertAllowed(transfer, type);
            return toDto(transfer);
        }));

        // tranzaksiya YOXDUR: bank çağırışı DB connection-ı saxlamır
        TransferStatus target = transitions.get(type).applyProcessing(before);
        if (!before.getStatus().canMoveTo(target)) {
            throw new IllegalStateException("Transition " + type + " tried to move transfer " + transferId
                    + " from " + before.getStatus() + " to illegal status " + target);
        }

        // tx 2: yenidən yüklə, kimsə dəyişməyibsə yaz
        return Objects.requireNonNull(transactionTemplate.execute(status -> commit(before, type, target)));
    }

    private TransferDto commit(TransferDto before, TransitionType type, TransferStatus target) {
        Transfer transfer = getTransfer(before.getId());
        TransferStatus from = before.getStatus();
        if (transfer.getTransferStatus() != from) {
            throw new ApplicationException(Errors.CONCURRENT_TRANSFER_UPDATE, Map.of("id", before.getId()));
        }
        transfer.setTransferStatus(target);
        TransferDto after = toDto(transferRepository.save(transfer));
        log.info("Transfer {} {} --{}--> {}", after.getId(), from, type, target);
        return after;
    }

    private void assertAllowed(Transfer transfer, TransitionType type) {
        boolean allowed = transfer.getTransferStatus().getNextTransition()
                .filter(type::equals)
                .isPresent();
        if (!allowed) {
            throw new ApplicationException(Errors.ACCOUNT_CANT_MAKE_TRANSACTION,
                    Map.of("id", transfer.getId(), "transition", type, "status", transfer.getTransferStatus()));
        }
    }

    private Transfer getTransfer(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new ApplicationException(Errors.ACCOUNT_NOT_FOUND, Map.of("id", id)));
    }

    private TransferDto toDto(Transfer transfer) {
        return modelMapper.map(transfer, TransferDto.class);
    }
}