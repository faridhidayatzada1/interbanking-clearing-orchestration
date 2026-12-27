package com.saga.state.interbankingclearingorchestrator.service.transaction;

import com.saga.state.interbankingclearingorchestrator.rest.mock.BankTransactionDto;
import com.saga.state.interbankingclearingorchestrator.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IncreaseTargetAccountBalance implements Transition<TransferDto> {

    private static final TransitionType TYPE = TransitionType.INCREASE_TARGET_BALANCE;
    private final TransferServiceHttpCall bank;
    @Override
    public TransitionType getType() {
        return TYPE;
    }

    @Override
    public TransferStatus applyProcessing(TransferDto transfer) {
        BankOutcome outcome = bank.executeHttpCall(BankTransactionDto.of(
                TYPE.idempotencyId(transfer.getIdempotencyKey()),
                transfer.getTargetIban(),
                transfer.getAmount()));

        return switch (outcome) {
            case ACCEPTED -> TransferStatus.COMPLETED;
            case REJECTED -> TransferStatus.COMPENSATING;   // pul çıxıb, qaytarmaq lazımdır
        };
    }
}
