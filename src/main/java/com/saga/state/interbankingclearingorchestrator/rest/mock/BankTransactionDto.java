package com.saga.state.interbankingclearingorchestrator.rest.mock;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class BankTransactionDto {

    private String idempotencyId;   // hələ istifadə olunmur, səbəbini sonra görəcəksən
    private String iban;
    private BigDecimal amount;      // mənfi = pul çıxır, müsbət = pul gəlir

    public static BankTransactionDto of(String idempotencyId,String iban, BigDecimal amount){
        BankTransactionDto dto = new BankTransactionDto();
        dto.setIdempotencyId(idempotencyId);
        dto.setIban(iban);
        dto.setAmount(amount);
        return dto;
    }


}
