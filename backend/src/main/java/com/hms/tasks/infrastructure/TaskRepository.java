package com.hms.tasks.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.tasks.domain.TaskEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskEntity, UUID> {
    Optional<TaskEntity> findByDedupeKey(String dedupeKey);

    Optional<TaskEntity> findByHandoffIdAndTypeAndStatus(UUID handoffId, String type, String status);

    List<TaskEntity> findByEncounterIdAndStatusOrderByCreatedAtDesc(UUID encounterId, String status);

    List<TaskEntity> findByEncounterIdAndTypeAndStatus(UUID encounterId, String type, String status);

    List<TaskEntity> findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(UUID encounterId, String type, String status);
}
