package com.saga.state.interbankingclearingorchestrator.errors;

import org.springframework.http.HttpStatus;

public interface ErrorResponse {
    String getMessage();
    String getKey();
    HttpStatus getHttpStatus();
}
