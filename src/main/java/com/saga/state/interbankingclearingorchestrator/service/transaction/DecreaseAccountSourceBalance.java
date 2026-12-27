package com.saga.state.interbankingclearingorchestrator.service.transaction;

import com.saga.state.interbankingclearingorchestrator.rest.mock.BankTransactionDto;
import com.saga.state.interbankingclearingorchestrator.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DecreaseAccountSourceBalance implements Transition<TransferDto> {

    private static final TransitionType TYPE = TransitionType.DECREASE_SOURCE_BALANCE;
    private final TransferServiceHttpCall bank;

    @Override
    public TransitionType getType() { return TYPE; }

    @Override
    public TransferStatus applyProcessing(TransferDto transfer) {
        BankOutcome outcome = bank.executeHttpCall(BankTransactionDto.of(
                TYPE.idempotencyId(transfer.getIdempotencyKey()),
                transfer.getSourceIban(),
                transfer.getAmount().negate()));

        return switch (outcome) {
            case ACCEPTED -> TransferStatus.SOURCE_BALANCE_DECREASED;
            case REJECTED -> TransferStatus.FAILED;          // pul çıxmayıb, geri qaytaracaq nə yoxdur
        };
    }
}