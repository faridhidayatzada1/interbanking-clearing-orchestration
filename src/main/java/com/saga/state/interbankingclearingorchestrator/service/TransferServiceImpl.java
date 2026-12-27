package com.saga.state.interbankingclearingorchestrator.service;


import com.saga.state.interbankingclearingorchestrator.domain.Transfer;
import com.saga.state.interbankingclearingorchestrator.errors.ApplicationException;
import com.saga.state.interbankingclearingorchestrator.errors.Errors;
import com.saga.state.interbankingclearingorchestrator.repository.TransferRepository;
import com.saga.state.interbankingclearingorchestrator.rest.dto.TransferRequestDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferServiceImpl implements TransferService {

    private static final int MAX_KEY_LENGTH = 128;

    private final TransferRepository transferRepository;
    private final TransitionService transitionService;
    private final ModelMapper modelMapper;

    @Override
    public TransferDto transfer(String idempotencyKey, TransferRequestDto request) {
        validate(idempotencyKey, request);
        log.info("Transfer requested: key={} {}", idempotencyKey, request);

        TransferDto transfer = modelMapper.map(findOrCreate(idempotencyKey, request), TransferDto.class);
        return drive(transfer);
    }

    @Override
    public Optional<TransferDto> find(String idempotencyKey) {
        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .map(transfer -> modelMapper.map(transfer, TransferDto.class));
    }

    /** Statusdan növbəti addımı götürür və terminal statusa çatana qədər təkrarlayır. */
    private TransferDto drive(TransferDto transfer) {
        TransferDto current = transfer;
        while (!current.getStatus().isTerminal()) {
            TransitionType next = current.getStatus().getNextTransition().orElseThrow();
            current = transitionService.apply(current.getId(), next);
        }
        log.info("Transfer {} finished with status {}", current.getId(), current.getStatus());
        return current;
    }

    private Transfer findOrCreate(String key, TransferRequestDto request) {
        return transferRepository.findByIdempotencyKey(key)
                .map(existing -> requireSameRequest(existing, request))
                .orElseGet(() -> create(key, request));
    }

    private Transfer create(String key, TransferRequestDto request) {
        try {
            return transferRepository.saveAndFlush(Transfer.create(
                    key, request.getSourceIban(), request.getTargetIban(), request.getAmount()));
        } catch (DataIntegrityViolationException e) {
            // Eyni açarlı paralel sorğu bizdən əvvəl yazdı: onun sətri həqiqətdir.
            return transferRepository.findByIdempotencyKey(key)
                    .map(existing -> requireSameRequest(existing, request))
                    .orElseThrow(() -> e);
        }
    }

    private Transfer requireSameRequest(Transfer existing, TransferRequestDto request) {
        boolean same = existing.getSourceIban().equals(request.getSourceIban())
                && existing.getTargetIban().equals(request.getTargetIban())
                && existing.getAmount().compareTo(request.getAmount()) == 0;
        if (!same) {
            throw new ApplicationException(Errors.IDEMPOTENCY_KEY_CONFLICT,
                    Map.of("idempotencyKey", existing.getIdempotencyKey()));
        }
        return existing;
    }

    private static void validate(String key, TransferRequestDto request) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw invalid("idempotency key must be 1.." + MAX_KEY_LENGTH + " characters");
        }
        if (request == null) {
            throw invalid("request body is required");
        }
        if (request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw invalid("amount must be greater than zero");
        }
        if (isBlank(request.getSourceIban()) || isBlank(request.getTargetIban())) {
            throw invalid("sourceIban and destinationIban are required");
        }
        if (request.getSourceIban().equals(request.getTargetIban())) {
            throw invalid("source and destination accounts must differ");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ApplicationException invalid(String reason) {
        return new ApplicationException(Errors.INVALID_TRANSFER_REQUEST, Map.of("reason", reason));
    }
}
