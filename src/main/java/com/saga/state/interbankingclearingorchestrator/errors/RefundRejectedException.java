package com.saga.state.interbankingclearingorchestrator.errors;

public class RefundRejectedException extends IllegalStateException {

    public RefundRejectedException(Long transferId) {
        super("Bank rejected the refund of transfer " + transferId + "; manual intervention required");
    }
}
