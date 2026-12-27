package com.saga.state.interbankingclearingorchestrator.service;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransferDto {

    private Long id;
    private String idempotencyKey;
    private String sourceIban;
    private String targetIban;
    private BigDecimal amount;
    private TransferStatus status;
}
