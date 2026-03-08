package com.hms.encounter.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "encounters")
public class EncounterEntity {
    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "archetype", nullable = false)
    private String archetype;

    @Column(name = "state", nullable = false)
    private String state;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "department_id", nullable = false)
    private String departmentId;

    @Column(name = "responsible_user_id")
    private String responsibleUserId;

    @Column(name = "responsible_role")
    private String responsibleRole;

    @Column(name = "last_transition", nullable = false)
    private String lastTransition;

    @Column(name = "business_version", nullable = false)
    private long businessVersion;

    @Version
    @Column(name = "lock_version", nullable = false)
    private long lockVersion;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EncounterEntity() {
    }

    public EncounterEntity(
            UUID id,
            UUID patientId,
            String archetype,
            String state,
            String reason,
            String departmentId,
            String responsibleUserId,
            String responsibleRole,
            String lastTransition,
            long businessVersion,
            Instant openedAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.patientId = patientId;
        this.archetype = archetype;
        this.state = state;
        this.reason = reason;
        this.departmentId = departmentId;
        this.responsibleUserId = responsibleUserId;
        this.responsibleRole = responsibleRole;
        this.lastTransition = lastTransition;
        this.businessVersion = businessVersion;
        this.openedAt = openedAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPatientId() {
        return patientId;
    }

    public String getArchetype() {
        return archetype;
    }

    public String getState() {
        return state;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public String getReason() {
        return reason;
    }

    public String getResponsibleUserId() {
        return responsibleUserId;
    }

    public String getResponsibleRole() {
        return responsibleRole;
    }

    public String getLastTransition() {
        return lastTransition;
    }

    public long getBusinessVersion() {
        return businessVersion;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void transitionTo(EncounterState nextState, TransitionType transitionType, String responsibleUserId, String responsibleRole, Instant now) {
        this.state = nextState.name();
        this.lastTransition = transitionType.name();
        this.responsibleUserId = responsibleUserId;
        this.responsibleRole = responsibleRole;
        this.businessVersion += 1;
        this.updatedAt = now;
    }
}
