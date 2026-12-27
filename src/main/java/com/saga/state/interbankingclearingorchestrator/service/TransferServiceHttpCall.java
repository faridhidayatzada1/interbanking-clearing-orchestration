package com.saga.state.interbankingclearingorchestrator.service;

import com.saga.state.interbankingclearingorchestrator.config.BankClient;
import com.saga.state.interbankingclearingorchestrator.errors.BankUnavailableException;
import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferResponseDto;
import com.saga.state.interbankingclearingorchestrator.rest.mock.BankTransactionDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferServiceHttpCall {


    private final BankClient bankClient;
    public BankOutcome executeHttpCall(BankTransactionDto dto){

        TransferResponseDto response;

          try{
                response = bankClient.transfer(dto);
          }catch (RestClientException e){
              log.error(">>> Bank rejected: {}", e.getMessage());
              throw new BankUnavailableException("Bank call failed: " + e.getMessage(), e);
          }
        log.info("Bank answered idempotencyId={} status={}",
                dto.getIdempotencyId(), response == null ? null : response.getStatus());
        if (response == null || response.getStatus() == null) {
            throw new BankUnavailableException("Bank answered without a status");
        }
        return switch (response.getStatus()) {
            case TransferResponseDto.SUCCESS -> BankOutcome.ACCEPTED;
            case TransferResponseDto.FAILED -> BankOutcome.REJECTED;
            default -> throw new BankUnavailableException("Unknown status " + response.getStatus());
        };
    }

}
