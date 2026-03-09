package com.hms.encounter.infrastructure;

import java.util.Optional;
import java.util.UUID;

import com.hms.encounter.domain.HandoffEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HandoffRepository extends JpaRepository<HandoffEntity, UUID> {
    Optional<HandoffEntity> findByEncounterIdAndStatus(UUID encounterId, String status);

    Optional<HandoffEntity> findByHandoffIdAndEncounterId(UUID handoffId, UUID encounterId);

    Optional<HandoffEntity> findTopByEncounterIdOrderByRequestedAtDesc(UUID encounterId);
}
