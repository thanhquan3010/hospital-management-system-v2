package com.hms.safety.infrastructure;

import java.util.UUID;

import com.hms.safety.domain.OverrideRequestEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OverrideRequestRepository extends JpaRepository<OverrideRequestEntity, UUID> {
}

