package com.saga.state.interbankingclearingorchestrator.service;

import java.util.Locale;

public enum TransitionType {

    DECREASE_SOURCE_BALANCE,    // irəli addım 1
    INCREASE_TARGET_BALANCE,    // irəli addım 2
    INCREASE_SOURCE_BALANCE;     // kompensasiya


    public String idempotencyId(String transferIdempotencyKey){
        return transferIdempotencyKey + ":" + this.name().toLowerCase(Locale.ROOT);
    }
}
