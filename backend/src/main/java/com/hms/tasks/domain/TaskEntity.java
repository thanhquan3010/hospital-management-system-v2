package com.hms.tasks.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tasks")
public class TaskEntity {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "encounter_id", nullable = false)
    private UUID encounterId;

    @Column(name = "handoff_id")
    private UUID handoffId;

    @Column(name = "type", nullable = false)
    private String type;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "priority", nullable = false)
    private String priority;

    @Column(name = "assignee_role")
    private String assigneeRole;

    @Column(name = "assignee_user_id")
    private String assigneeUserId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "gate_ids", columnDefinition = "text")
    private String gateIds;

    @Column(name = "blocking_codes", columnDefinition = "text")
    private String blockingCodes;

    @Column(name = "dedupe_key", nullable = false)
    private String dedupeKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected TaskEntity() {
    }

    public TaskEntity(
            UUID id,
            UUID encounterId,
            UUID handoffId,
            String type,
            String status,
            String priority,
            String assigneeRole,
            String assigneeUserId,
            String title,
            String description,
            String gateIds,
            String blockingCodes,
            String dedupeKey,
            Instant createdAt,
            Instant updatedAt,
            Instant completedAt,
            Instant cancelledAt
    ) {
        this.id = id;
        this.encounterId = encounterId;
        this.handoffId = handoffId;
        this.type = type;
        this.status = status;
        this.priority = priority;
        this.assigneeRole = assigneeRole;
        this.assigneeUserId = assigneeUserId;
        this.title = title;
        this.description = description;
        this.gateIds = gateIds;
        this.blockingCodes = blockingCodes;
        this.dedupeKey = dedupeKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.completedAt = completedAt;
        this.cancelledAt = cancelledAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEncounterId() {
        return encounterId;
    }

    public UUID getHandoffId() {
        return handoffId;
    }

    public String getType() {
        return type;
    }

    public String getStatus() {
        return status;
    }

    public String getPriority() {
        return priority;
    }

    public String getAssigneeRole() {
        return assigneeRole;
    }

    public String getAssigneeUserId() {
        return assigneeUserId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getGateIds() {
        return gateIds;
    }

    public String getBlockingCodes() {
        return blockingCodes;
    }

    public String getDedupeKey() {
        return dedupeKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void complete(Instant now) {
        this.status = TaskStatus.COMPLETED.name();
        this.updatedAt = now;
        this.completedAt = now;
    }

    public void cancel(Instant now) {
        this.status = TaskStatus.CANCELLED.name();
        this.updatedAt = now;
        this.cancelledAt = now;
    }
}
