package com.saga.state.interbankingclearingorchestrator.config;

import com.saga.state.interbankingclearingorchestrator.rest.mock.BankTransactionDto;
import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@Component
@FeignClient(name = "bank", url = "${bank.api.base-url}")
public interface BankClient {

    @PutMapping
    TransferResponseDto transfer(@RequestBody BankTransactionDto dto);
}
