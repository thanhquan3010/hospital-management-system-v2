package com.hms.shared.application;

import java.time.Clock;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.shared.infrastructure.persistence.IdempotencyRecordEntity;
import com.hms.shared.infrastructure.persistence.IdempotencyRecordRepository;

import org.springframework.stereotype.Service;

@Service
public class IdempotencyService {
    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public IdempotencyService(IdempotencyRecordRepository repository, ObjectMapper objectMapper, Clock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public <T> Optional<T> find(String endpointKey, String idempotencyKey, Class<T> type) {
        return repository.findById(compositeKey(endpointKey, idempotencyKey))
                .map(IdempotencyRecordEntity::getResponseBody)
                .map(body -> deserialize(body, type));
    }

    public void store(String endpointKey, String idempotencyKey, Object responseBody) {
        repository.save(
                new IdempotencyRecordEntity(
                        compositeKey(endpointKey, idempotencyKey),
                        endpointKey,
                        idempotencyKey,
                        serialize(responseBody),
                        clock.instant()
                )
        );
    }

    private String compositeKey(String endpointKey, String idempotencyKey) {
        return endpointKey + "::" + idempotencyKey;
    }

    private String serialize(Object responseBody) {
        try {
            return objectMapper.writeValueAsString(responseBody);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize idempotent response body", exception);
        }
    }

    private <T> T deserialize(String body, Class<T> type) {
        try {
            return objectMapper.readValue(body, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize idempotent response body", exception);
        }
    }
}

