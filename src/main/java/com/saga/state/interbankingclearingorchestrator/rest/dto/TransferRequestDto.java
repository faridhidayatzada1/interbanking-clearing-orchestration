package com.saga.state.interbankingclearingorchestrator.rest.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransferRequestDto {

    private String sourceIban;
    private String targetIban;
    private BigDecimal amount;
}
