package com.saga.state.interbankingclearingorchestrator.service;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

public enum TransferStatus {

    CREATED(TransitionType.DECREASE_SOURCE_BALANCE),
    SOURCE_BALANCE_DECREASED(TransitionType.INCREASE_TARGET_BALANCE),
    COMPENSATING(TransitionType.INCREASE_SOURCE_BALANCE),

    COMPLETED,
    COMPENSATED,
    FAILED;

    private final TransitionType nextTransition;

    TransferStatus() {
        this(null);
    }

    TransferStatus(TransitionType nextTransition) {
        this.nextTransition = nextTransition;
    }

    public boolean isTerminal() {
        return nextTransition == null;
    }

    public Optional<TransitionType> getNextTransition() {
        return Optional.ofNullable(nextTransition);
    }

    public Set<TransferStatus> successors() {
        return switch (this) {
            case CREATED -> EnumSet.of(SOURCE_BALANCE_DECREASED, FAILED);
            case SOURCE_BALANCE_DECREASED -> EnumSet.of(COMPLETED, COMPENSATING);
            case COMPENSATING -> EnumSet.of(COMPENSATED);
            case COMPLETED, COMPENSATED, FAILED -> EnumSet.noneOf(TransferStatus.class);
        };
    }

    public boolean canMoveTo(TransferStatus target) {
        return target != null && successors().contains(target);
    }
}
