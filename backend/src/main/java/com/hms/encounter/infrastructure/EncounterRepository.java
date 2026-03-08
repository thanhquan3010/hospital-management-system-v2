package com.hms.encounter.infrastructure;

import java.util.UUID;

import com.hms.encounter.domain.EncounterEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EncounterRepository extends JpaRepository<EncounterEntity, UUID> {
}

