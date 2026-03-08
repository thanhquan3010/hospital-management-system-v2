package com.hms.shared.infrastructure.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "idempotency_records")
public class IdempotencyRecordEntity {
    @Id
    @Column(name = "composite_key", nullable = false)
    private String compositeKey;

    @Column(name = "endpoint_key", nullable = false)
    private String endpointKey;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "response_body", nullable = false, columnDefinition = "text")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyRecordEntity() {
    }

    public IdempotencyRecordEntity(
            String compositeKey,
            String endpointKey,
            String idempotencyKey,
            String responseBody,
            Instant createdAt
    ) {
        this.compositeKey = compositeKey;
        this.endpointKey = endpointKey;
        this.idempotencyKey = idempotencyKey;
        this.responseBody = responseBody;
        this.createdAt = createdAt;
    }

    public String getResponseBody() {
        return responseBody;
    }
}

