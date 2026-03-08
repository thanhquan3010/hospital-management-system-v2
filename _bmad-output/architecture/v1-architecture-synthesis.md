# V1 Architecture Synthesis

## Scope

This document consolidates the final v1 architecture decisions for the hospital management system and is intended to feed:

- Spring domain model implementation
- application service and REST contract design
- permission and safety policy implementation
- event schema design
- pilot deployment design

It builds on:

- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [encounter-state-machine-and-archetype-policy-matrix.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-state-machine-and-archetype-policy-matrix.md)

## 1. System Position

The v1 system is an encounter-centered safety kernel delivered as a modular monolith.

Primary optimization goals:

1. Safety
2. Auditability
3. Portability

Secondary priorities:

1. Clinician UX
2. Delivery speed
3. Low operational complexity

## 2. Bounded Modules

The core module boundaries remain:

1. `Patient Identity`
2. `Encounter Lifecycle`
3. `Order Management`
4. `Task Escalation`
5. `Safety Controls`
6. `Audit / Event Ledger`

Authoritative ownership:

- patient truth -> `Patient Identity`
- encounter truth -> `Encounter Lifecycle`
- order truth -> `Order Management`
- task truth -> `Task Escalation`
- event truth -> `Audit / Event Ledger`

`Safety Controls` owns policy evaluation, override, break-glass, and degraded-mode restrictions, but does not own encounter/order/task truth.

## 3. Encounter State Model

### Shared States

```java
public enum EncounterState {
    REGISTERED,
    CHECKED_IN,
    UNDER_ASSESSMENT,
    UNDER_CONSULTATION,
    ORDERS_ACTIVE,
    TREATMENT_IN_PROGRESS,
    HANDOFF_PENDING,
    READY_FOR_DISCHARGE,
    CLOSED
}
```

### Archetypes

```java
public enum EncounterArchetype {
    OUTPATIENT_CONSULTATION,
    EMERGENCY_VISIT,
    INPATIENT_ADMISSION
}
```

### Reopen Targets

| Archetype | Reopen Target |
|---|---|
| `OUTPATIENT_CONSULTATION` | `UNDER_CONSULTATION` |
| `EMERGENCY_VISIT` | `TREATMENT_IN_PROGRESS` |
| `INPATIENT_ADMISSION` | `TREATMENT_IN_PROGRESS` |

## 4. Role-to-Transition Matrix

This should feed Spring authorization policies and API authorization checks.

| Transition | Initiate | Approval | Forbidden | Notes |
|---|---|---|---|---|
| `REGISTERED -> CHECKED_IN` | receptionist, nurse | none | pharmacist, lab technician | admin/supervisor only for corrective intervention |
| `CHECKED_IN -> UNDER_ASSESSMENT` | nurse | none | receptionist, pharmacist, lab technician | doctor/admin/supervisor only when operationally necessary |
| `UNDER_ASSESSMENT -> UNDER_CONSULTATION` | nurse, doctor | none | receptionist, pharmacist, lab technician | shared clinical transition |
| `UNDER_CONSULTATION -> ORDERS_ACTIVE` | doctor | none for normal orders | receptionist, nurse, lab technician, pharmacist | supervisor/admin have no routine role |
| `ORDERS_ACTIVE -> TREATMENT_IN_PROGRESS` | nurse, doctor | none | receptionist | pharmacist/lab technician may progress only their scoped work, not the encounter globally |
| `TREATMENT_IN_PROGRESS -> HANDOFF_PENDING` | nurse, doctor | none to request | receptionist, pharmacist, lab technician | requester must currently own responsibility |
| `HANDOFF_PENDING -> TREATMENT_IN_PROGRESS` | receiving nurse, receiving doctor | explicit acknowledgment by receiving role | receptionist, pharmacist, lab technician | supervisor/admin may force reassign only in escalation cases |
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | doctor | none unless blockers exist | receptionist, nurse, pharmacist, lab technician | blockers shift to override or dual-approval flow |
| `READY_FOR_DISCHARGE -> CLOSED` | doctor | none if all checks pass; dual approval on forced override | receptionist, nurse, pharmacist, lab technician | supervisor/admin required for forced override |
| `CLOSED -> REOPENED TARGET` | doctor, supervisor, admin | doctor + supervisor/admin | receptionist, nurse, pharmacist, lab technician | always exceptional |

### Permission Model

Preferred authorization depth:

- role
- department
- encounter relationship
- break-glass override path

Practical implications:

- pharmacists see medication-relevant subset by default
- lab technicians see lab-relevant context only
- patients are not first-class encounter users in v1

## 5. Handoff Policy

### Core Rules

- Only the currently responsible doctor or nurse may request a handoff.
- Only the receiving doctor or receiving nurse may accept it.
- Primary responsibility handoff is single-threaded in v1: one encounter cannot have multiple pending primary handoffs at once.
- Reassignment before acceptance is allowed only for requester or supervisor, and must be logged.

### Required Handoff Data

- encounter ID
- patient ID
- current encounter state
- reason for handoff
- summary of current condition
- open orders
- pending tasks
- blockers
- urgency
- requested receiving role or person
- timestamp
- requester identity

### Timeout and Escalation

| Archetype | Timeout | Escalation Path |
|---|---|---|
| `EMERGENCY_VISIT` | 5 minutes | receiving assignee -> department supervisor -> admin/operations supervisor |
| `INPATIENT_ADMISSION` | 15 minutes | receiving assignee -> department supervisor -> admin/operations supervisor |
| `OUTPATIENT_CONSULTATION` | 10 minutes | receiving assignee -> department supervisor -> admin/operations supervisor |

### Emitted Events

- `HandoffPending`
- `HandoffAcknowledgmentMissing`
- `HandoffAccepted`
- `HandoffReassigned`
- `TaskEscalated`

## 6. Task Generation Policy

These rules should feed `Task Escalation` application services and event handlers.

| Trigger Event | Task Owner Role | Priority | Due Time | Escalation |
|---|---|---|---|---|
| `CriticalOrderCreated` | nurse or lab technician/pharmacist depending on order type | high | immediate for emergency, otherwise workflow SLA | overdue -> responsible lead -> supervisor |
| `AbnormalLabResultReceived` | doctor | critical | immediate | unreviewed within SLA -> supervising doctor + nurse dashboard alert |
| `HandoffPending` | receiving role | high | archetype timeout | timeout -> supervisor |
| `SafetyOverrideRequested` | doctor or pharmacist approver | critical | immediate | unresolved request blocks downstream action and alerts supervisor if overdue |
| `DischargeBlocked` | doctor | high | before closure | unresolved blocker keeps encounter from closure and may notify supervisor if threshold exceeded |
| `DegradedModeReconciliationNeeded` | admin or DevOps/operator with operational owner | critical | immediate after recovery | unresolved gap -> ops lead + admin + audit review |

## 7. Order Scope in V1

| Order Type | V1 Status | Can Block Discharge | Can Trigger Safety Override | External Integration |
|---|---|---|---|---|
| medication | day one | yes | yes | pharmacy |
| lab | day one | yes when required results unresolved | indirectly through abnormal result/review | lab system |
| imaging | later | later policy | not in v1 | yes |
| procedure | later | not in v1 | later | maybe |
| referral | later | no | no | no in v1 |

## 8. Discharge Policy

### Discharge Checklist

| Check | Policy |
|---|---|
| no unresolved critical tasks | mandatory |
| no unacknowledged handoff | mandatory |
| no unresolved medication conflicts | mandatory |
| discharge note completed | mandatory unless override |
| follow-up instructions present | mandatory unless override |
| prescription reviewed | mandatory if prescriptions exist |
| lab results reviewed | mandatory unless override when relevant |
| patient identity verified | mandatory |
| encounter not in degraded unreconciled state | mandatory |
| break-glass review completed | not required in v1 for discharge itself |

### Discharge Rules

- Discharge is initiated by doctor only.
- If all checks pass, transition may proceed normally.
- If safety blockers exist, discharge is blocked or enters override flow.
- Forced discharge requires stronger approval, especially when critical tasks remain open.
- Discharge is not permitted during degraded mode.

### Owner and Events

Owners:

- `Encounter Lifecycle`
- `Safety Controls`
- `Task Escalation`

Events:

- `EncounterReadyForDischarge`
- `DischargeBlocked`
- `OverrideRequested`
- `OverrideGranted`
- `OverrideDenied`

## 9. Reopen Policy

### Valid Reasons

- discharge error
- late critical result
- documentation correction with clinical consequence
- medication issue discovered after closure
- billing/admin reason with clinical impact
- reconciliation gap after degraded mode

### Rules

- Reopen window: up to 72 hours by default
- Beyond 72 hours: requires exceptional supervisor/admin approval
- Reopened encounters remain visibly flagged forever
- Prior discharge artifacts remain in history and become superseded, not deleted
- Reopening requires dual approval: doctor + supervisor/admin

### Owner and Events

Owners:

- `Encounter Lifecycle`
- `Safety Controls`
- `Audit / Event Ledger`

Events:

- `EncounterReopenRequested`
- `OverrideGranted` or `OverrideDenied`
- `EncounterReopened`

## 10. Degraded-Mode Policy

Degraded mode is a system operational context, not an encounter state.

### Allowed

- patient check-in
- order creation with degraded marker and restricted scope
- limited corrective order modification by doctor/pharmacist with logging
- break-glass access
- manual/offline entry with later backfill

### Forbidden

- discharge
- encounter closure
- destructive corrections

### Governance

- Degraded mode may be declared automatically by health rule or manually by DevOps/operator/admin.
- Degraded mode may be cleared by DevOps/operator plus admin confirmation.
- Reconciliation is owned by admin/operations owner with module-owner participation and audit oversight.

### Events

- `DegradedModeEntered`
- `TransitionMarkedForReconciliation`
- `UnresolvedReconciliationGapDetected`
- `DegradedModeReconciled`

## 11. Event Contract Standard

### Required On All Events

- `eventId`
- `timestamp`
- `sourceModule`
- `actorId` or system actor
- `role`
- `operationalMode`
- `correlationId`

### Required On Some Events

- `encounterId`
- `patientId`
- `orderId`
- `taskId`
- `archetype`
- `reason`

### Recommended Envelope

```json
{
  "eventId": "evt_123",
  "eventType": "HandoffPending",
  "timestamp": "2026-03-08T23:00:00Z",
  "sourceModule": "encounter",
  "actorId": "usr_456",
  "role": "DOCTOR",
  "operationalMode": "NORMAL",
  "correlationId": "corr_789",
  "encounterId": "enc_123",
  "patientId": "pat_111",
  "archetype": "EMERGENCY_VISIT",
  "reason": "Shift transfer"
}
```

## 12. Notification and Alerting Policy

| Event | Notify | Channel | Acknowledgment |
|---|---|---|---|
| medication conflict | doctor, pharmacist, assigned nurse | in-app | yes |
| abnormal lab result | doctor, assigned nurse | in-app, optional SMS for critical emergency escalation | yes |
| overdue critical task | task owner, supervisor | in-app, email | yes for supervisor-escalated tasks |
| handoff timeout | requester, receiving role, supervisor | in-app, email | yes |
| unauthorized access attempt | admin, security/compliance, ops | ops alert, email | yes |
| degraded mode entered | all active clinical users, admin, DevOps/operator | in-app banner, ops alert, email | no for all users, yes for ops owner |
| break-glass used | admin/compliance | email, audit queue | yes in review workflow |

## 13. Integration Failure Policy

| Integration | Behavior | Event | Alerting |
|---|---|---|---|
| lab unavailable | queue non-urgent exchanges, manual fallback for urgent care | `LAB_INTEGRATION_UNAVAILABLE`, `LAB_RESULT_SYNC_FAILED` | doctor/nurse for affected encounter, ops for service failure |
| pharmacy unavailable | queue, manual fallback if clinically necessary | `PHARMACY_INTEGRATION_UNAVAILABLE`, `MEDICATION_DISPATCH_SYNC_FAILED` | doctor/pharmacist, ops |
| SSO unavailable | block normal login, allow emergency break-glass fallback for preauthorized local accounts only | `SSO_UNAVAILABLE` | admin, ops, security |
| notifications unavailable | retry then degrade to in-app only | `NOTIFICATION_DELIVERY_FAILED` | ops unless patient-critical communication impacted |
| monitoring unavailable | app continues with local fallback logs and secondary-channel alert | `MONITORING_PIPELINE_UNAVAILABLE` | ops immediately |

## 14. API and Workflow Style

Preferred style:

- REST for client-facing APIs
- internal event-driven workflow inside the monolith
- synchronous validation plus asynchronous completion flows where appropriate

### Contract Guidance

- UIs should call explicit transition endpoints, not generic state patch endpoints.
- UIs should use both subscription and polling, with polling as resilience fallback.
- Protected transitions should return gate IDs, blocking reasons, and emitted event references.

### Recommended Example Shape

```json
{
  "encounterId": "enc_123",
  "command": "MARK_READY_FOR_DISCHARGE",
  "outcome": "BLOCK",
  "gateIds": [
    "GATE-NO-BLOCKING-TASKS",
    "GATE-DISCHARGE-SAFETY"
  ],
  "events": [
    "DischargeBlocked"
  ]
}
```

## 15. Data Retention and Audit Integrity

- Clinical data may not be hard-deleted.
- Corrections must be append-only.
- Non-clinical operational logs should be retained for at least 1 year.
- Audit exports should be signed or otherwise tamper-evident.
- Reconciliation records should be retained as long as clinical audit logs.

## 16. Pilot Deployment Constraints

Pilot stack accepted for v1:

- Cloudflare
- Fly.io
- Supabase

### Design Assumptions

- managed-service limits must be expected
- regional and service maturity differences may affect resilience
- external integration reliability may vary
- fallback and reconciliation controls must be stronger than in simpler SaaS apps

### Must Remain Portable

- Spring domain model
- PostgreSQL schema
- auth abstraction
- storage abstraction
- event contract model
- deployment manifests

### Avoid Vendor Lock-In For

- auth logic
- queue and event abstractions
- file storage interfaces
- observability contracts
- database-specific extensions where possible

## 17. Spring Implementation Guidance

Recommended package alignment:

```text
com.hms.patientidentity
com.hms.encounter
com.hms.orders
com.hms.tasks
com.hms.safety
com.hms.audit
com.hms.shared
```

Recommended policy interfaces:

```java
public interface EncounterPermissionPolicy {
    PermissionDecision canExecute(ActorContext actor, Encounter encounter, TransitionType transitionType);
}
```

```java
public interface EncounterSafetyPolicy {
    TransitionDecision evaluate(Encounter encounter, TransitionType transitionType, SafetyContext context);
}
```

```java
public interface TaskGenerationPolicy {
    List<TaskDraft> deriveTasks(DomainEvent event);
}
```

```java
public interface NotificationRoutingPolicy {
    List<NotificationRoute> routesFor(DomainEvent event);
}
```

## 18. Next Artifacts

The next useful design artifacts are:

1. role-to-module permission matrix
2. `EncounterCommandService` API contract draft
3. event catalog with payload schemas
4. task generation and SLA policy implementation spec
5. PostgreSQL schema ownership map
