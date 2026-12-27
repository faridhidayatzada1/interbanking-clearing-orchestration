package com.saga.state.interbankingclearingorchestrator.rest.mock;

import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferRequestDto;
import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferResponseDto;
import com.saga.state.interbankingclearingorchestrator.service.TransferDto;
import com.saga.state.interbankingclearingorchestrator.service.TransferService;
import com.saga.state.interbankingclearingorchestrator.service.TransferServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/v1/transfer")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PutMapping("/{idempotencyId}")
    public TransferResponseDto transfer(@PathVariable String idempotencyId,
                                        @RequestBody TransferRequestDto request) {
        return toResponse(transferService.transfer(idempotencyId, request));
    }

    /** Transferin cari statusu; onu irəli aparmır. */
    @GetMapping("/{idempotencyId}")
    public ResponseEntity<TransferResponseDto> status(@PathVariable String idempotencyId) {
        return ResponseEntity.of(transferService.find(idempotencyId).map(TransferController::toResponse));
    }

    private static TransferResponseDto toResponse(TransferDto transfer) {
        return TransferResponseDto.builder()
                .idempotencyId(transfer.getIdempotencyKey())
                .status(transfer.getStatus().name())
                .build();
    }
}
