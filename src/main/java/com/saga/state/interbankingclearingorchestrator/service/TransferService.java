package com.saga.state.interbankingclearingorchestrator.service;

import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferRequestDto;

import java.util.Optional;

public interface TransferService {

    /** Transferi yaradır (və ya mövcudunu davam etdirir) və terminal statusa qədər aparır. */
    TransferDto transfer(String idempotencyKey, TransferRequestDto request);

    /** Transferin saxlanmış vəziyyəti, onu irəli aparmadan. */
    Optional<TransferDto> find(String idempotencyKey);
}
