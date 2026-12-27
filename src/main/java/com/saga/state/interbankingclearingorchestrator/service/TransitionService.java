package com.saga.state.interbankingclearingorchestrator.service;

public interface TransitionService {

    /** Bir addımı icra edir və yeni statusu bazaya yazır. */
    TransferDto apply(Long transferId, TransitionType type);
}
