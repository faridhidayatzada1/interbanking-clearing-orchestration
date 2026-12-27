package com.saga.state.interbankingclearingorchestrator.service;

public interface Transition<T> {

    TransitionType getType();

    TransferStatus applyProcessing(T transfer);
}
