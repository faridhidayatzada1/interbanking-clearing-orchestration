package com.saga.state.interbankingclearingorchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@EnableFeignClients
@SpringBootApplication
public class InterbankingClearingOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterbankingClearingOrchestratorApplication.class, args);
    }

}
