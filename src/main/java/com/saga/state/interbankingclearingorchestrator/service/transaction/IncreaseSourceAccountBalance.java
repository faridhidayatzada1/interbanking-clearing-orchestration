package com.saga.state.interbankingclearingorchestrator.service.transaction;

import com.saga.state.interbankingclearingorchestrator.errors.RefundRejectedException;
import com.saga.state.interbankingclearingorchestrator.rest.mock.BankTransactionDto;
import com.saga.state.interbankingclearingorchestrator.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class IncreaseSourceAccountBalance implements Transition<TransferDto> {

    private static final TransitionType TYPE = TransitionType.INCREASE_SOURCE_BALANCE;

    private final TransferServiceHttpCall bank;

    @Override
    public TransitionType getType() {
        return TYPE;
    }

    @Override
    public TransferStatus applyProcessing(TransferDto transfer) {
        log.info("{} transfer={}", TYPE, transfer.getId());
        BankOutcome outcome = bank.executeHttpCall(BankTransactionDto.of(
                TYPE.idempotencyId(transfer.getIdempotencyKey()),
                transfer.getSourceIban(),
                transfer.getAmount()));

        if (outcome == BankOutcome.REJECTED) {
            throw new RefundRejectedException(transfer.getId());
        }
        return TransferStatus.COMPENSATED;
    }
}
