package com.saga.state.interbankingclearingorchestrator.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferResponseDto {

    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";


    private String idempotencyId;
    private String status;
    private String description;

}
