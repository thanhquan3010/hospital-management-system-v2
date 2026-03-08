# EncounterCommandService API Contract Draft

## Purpose

This document defines the client-facing and application-facing contract for `EncounterCommandService`.

It is intended to feed:

- Spring application service interfaces
- controller design
- frontend workflow integration
- permission checks
- safety/override integration
- emitted event references in API responses

It builds on:

- [encounter-state-machine-and-archetype-policy-matrix.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-state-machine-and-archetype-policy-matrix.md)
- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)

## 1. Contract Principles

1. Transitions are explicit commands, not generic state patches.
2. Each command is validated synchronously against permissions, state machine rules, and safety gates.
3. Downstream side effects such as task creation, notifications, and external integration calls are handled asynchronously through internal domain events.
4. Business blocking is returned as structured business outcome data with gate IDs, not only as opaque error strings.
5. Concurrency must be explicit to prevent stale transitions.

## 2. Service Interface

```java
public interface EncounterCommandService {
    CommandResult openEncounter(OpenEncounterCommand command);
    CommandResult checkIn(CheckInEncounterCommand command);
    CommandResult startAssessment(StartAssessmentCommand command);
    CommandResult startConsultation(StartConsultationCommand command);
    CommandResult activateOrders(ActivateOrdersCommand command);
    CommandResult startTreatment(StartTreatmentCommand command);
    CommandResult requestHandoff(RequestHandoffCommand command);
    CommandResult acceptHandoff(AcceptHandoffCommand command);
    CommandResult markReadyForDischarge(MarkReadyForDischargeCommand command);
    CommandResult closeEncounter(CloseEncounterCommand command);
    CommandResult reopenEncounter(ReopenEncounterCommand command);
}
```

## 3. Shared Command Result Model

### Outcome Enum

```java
public enum CommandOutcome {
    APPLIED,
    BLOCKED,
    REQUIRES_OVERRIDE,
    REQUIRES_DUAL_APPROVAL,
    ACCEPTED_ASYNC
}
```

### Response Shape

```java
public record CommandResult(
    String commandId,
    String encounterId,
    String transitionType,
    String fromState,
    String toState,
    CommandOutcome outcome,
    List<String> gateIds,
    List<BlockingReason> blockingReasons,
    List<RequiredApproval> requiredApprovals,
    List<EventReference> emittedEvents,
    boolean reconciliationRequired,
    String auditReference,
    Long encounterVersion
) {}
```

### BlockingReason

```java
public record BlockingReason(
    String code,
    String message,
    String ownerModule,
    String severity
) {}
```

### RequiredApproval

```java
public record RequiredApproval(
    String approvalType,
    List<String> requiredRoles,
    String reason
) {}
```

### EventReference

```java
public record EventReference(
    String eventId,
    String eventType,
    String sourceModule
) {}
```

## 4. HTTP Conventions

### Base Paths

- `POST /api/v1/encounters`
- `POST /api/v1/encounters/{encounterId}/check-in`
- `POST /api/v1/encounters/{encounterId}/assessment/start`
- `POST /api/v1/encounters/{encounterId}/consultation/start`
- `POST /api/v1/encounters/{encounterId}/orders/activate`
- `POST /api/v1/encounters/{encounterId}/treatment/start`
- `POST /api/v1/encounters/{encounterId}/handoffs`
- `POST /api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept`
- `POST /api/v1/encounters/{encounterId}/discharge-ready`
- `POST /api/v1/encounters/{encounterId}/close`
- `POST /api/v1/encounters/{encounterId}/reopen`

### Required Headers

- `X-Correlation-Id`
- `Idempotency-Key`
- `If-Match` for all commands after encounter creation

### HTTP Status Guidance

| Outcome | HTTP Status |
|---|---|
| created encounter | `201 Created` |
| applied transition | `200 OK` |
| async side effects accepted | `202 Accepted` when command commits but long-running post-processing is pending |
| validation failure | `422 Unprocessable Entity` |
| permission failure | `403 Forbidden` |
| stale version | `409 Conflict` |
| business blocked | `409 Conflict` |
| override required | `409 Conflict` |
| dual approval required | `409 Conflict` |

## 5. Shared Request Metadata

Every command after encounter creation should carry:

```json
{
  "expectedVersion": 12,
  "reason": "optional business reason",
  "actorContext": {
    "actorId": "usr_123",
    "role": "DOCTOR",
    "departmentId": "dep_er"
  }
}
```

`expectedVersion` is mandatory to support optimistic concurrency in the aggregate.

## 6. Command Contracts

### 6.1 Open Encounter

**Endpoint**

`POST /api/v1/encounters`

**Allowed Roles**

- receptionist
- nurse
- doctor
- admin/supervisor only for corrective or operational intervention

**Request**

```json
{
  "patientId": "pat_123",
  "archetype": "EMERGENCY_VISIT",
  "openedAt": "2026-03-08T23:10:00Z",
  "reason": "ER intake",
  "actorContext": {
    "actorId": "usr_001",
    "role": "RECEPTIONIST",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- `GATE-PATIENT-VALID`

**Success Events**

- `EncounterOpened`

**Success Response**

```json
{
  "commandId": "cmd_001",
  "encounterId": "enc_123",
  "transitionType": "OPEN_ENCOUNTER",
  "fromState": null,
  "toState": "REGISTERED",
  "outcome": "APPLIED",
  "gateIds": ["GATE-PATIENT-VALID"],
  "blockingReasons": [],
  "requiredApprovals": [],
  "emittedEvents": [
    {
      "eventId": "evt_101",
      "eventType": "EncounterOpened",
      "sourceModule": "encounter"
    }
  ],
  "reconciliationRequired": false,
  "auditReference": "aud_9001",
  "encounterVersion": 1
}
```

### 6.2 Check In

**Endpoint**

`POST /api/v1/encounters/{encounterId}/check-in`

**Allowed Roles**

- receptionist
- nurse
- admin/supervisor only for corrective intervention

**Request**

```json
{
  "expectedVersion": 1,
  "checkedInAt": "2026-03-08T23:12:00Z",
  "reason": "patient arrived",
  "actorContext": {
    "actorId": "usr_002",
    "role": "NURSE",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- state must be `REGISTERED`
- degraded mode adds `GATE-DEGRADED-MARK`

**Success Events**

- `EncounterCheckedIn`
- `TransitionMarkedForReconciliation` when degraded

### 6.3 Start Assessment

**Endpoint**

`POST /api/v1/encounters/{encounterId}/assessment/start`

**Allowed Roles**

- nurse
- doctor/admin/supervisor only when operationally necessary

**Validation / Gates**

- state must be `CHECKED_IN`
- degraded mode adds `GATE-DEGRADED-MARK`

**Success Events**

- `EncounterAssessmentStarted`

### 6.4 Start Consultation

**Endpoint**

`POST /api/v1/encounters/{encounterId}/consultation/start`

**Allowed Roles**

- nurse
- doctor

**Validation / Gates**

- state must be `UNDER_ASSESSMENT`
- degraded mode adds `GATE-DEGRADED-MARK`

**Success Events**

- `EncounterConsultationStarted`

### 6.5 Activate Orders

**Endpoint**

`POST /api/v1/encounters/{encounterId}/orders/activate`

**Allowed Roles**

- doctor

**Request**

```json
{
  "expectedVersion": 4,
  "activationReason": "treatment plan requires orders",
  "initialOrderScope": ["MEDICATION", "LAB"],
  "actorContext": {
    "actorId": "usr_doc_1",
    "role": "DOCTOR",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- state must be `UNDER_CONSULTATION`
- `GATE-ORDER-CONTEXT`
- degraded mode may block if essential order workflow is unavailable

**Success Events**

- `EncounterOrdersActivated`
- `OrderWorkflowEnabled`

### 6.6 Start Treatment

**Endpoint**

`POST /api/v1/encounters/{encounterId}/treatment/start`

**Allowed Roles**

- nurse
- doctor

**Validation / Gates**

- state must be `ORDERS_ACTIVE`
- `GATE-TREATMENT-READY`
- degraded mode adds reconciliation marker

**Success Events**

- `EncounterTreatmentStarted`

### 6.7 Request Handoff

**Endpoint**

`POST /api/v1/encounters/{encounterId}/handoffs`

**Allowed Roles**

- currently responsible doctor
- currently responsible nurse

**Request**

```json
{
  "expectedVersion": 6,
  "targetRole": "DOCTOR",
  "targetUserId": "usr_doc_2",
  "urgency": "HIGH",
  "reason": "shift transfer",
  "clinicalSummary": "Patient stabilized after initial treatment",
  "openOrderIds": ["ord_01", "ord_02"],
  "pendingTaskIds": ["tsk_09"],
  "blockers": [],
  "requestedAt": "2026-03-08T23:35:00Z",
  "actorContext": {
    "actorId": "usr_doc_1",
    "role": "DOCTOR",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- state must be `TREATMENT_IN_PROGRESS`
- `GATE-HANDOFF-TARGET`
- `GATE-HANDOFF-OPEN-TASKS`
- only one pending primary handoff allowed in v1

**Success Events**

- `HandoffPending`
- `TaskCreated`
- `HandoffAcknowledgmentTimerStarted`

**Business Notes**

- timeout is determined by archetype
- reassignment before acceptance is not part of this endpoint; it should be handled by a handoff-specific corrective action contract later

### 6.8 Accept Handoff

**Endpoint**

`POST /api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept`

**Allowed Roles**

- receiving doctor
- receiving nurse

**Request**

```json
{
  "expectedVersion": 7,
  "acceptedAt": "2026-03-08T23:38:00Z",
  "comment": "Accepted for next shift",
  "actorContext": {
    "actorId": "usr_doc_2",
    "role": "DOCTOR",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- state must be `HANDOFF_PENDING`
- actor must match receiving responsibility
- `GATE-HANDOFF-ACK`

**Success Events**

- `HandoffAccepted`
- `EncounterTreatmentResumed`

### 6.9 Mark Ready For Discharge

**Endpoint**

`POST /api/v1/encounters/{encounterId}/discharge-ready`

**Allowed Roles**

- doctor

**Request**

```json
{
  "expectedVersion": 8,
  "dischargeNoteCompleted": true,
  "followUpInstructionsPresent": true,
  "prescriptionReviewed": true,
  "labResultsReviewed": true,
  "patientIdentityVerified": true,
  "reason": "all discharge criteria met",
  "actorContext": {
    "actorId": "usr_doc_2",
    "role": "DOCTOR",
    "departmentId": "dep_opd"
  }
}
```

**Validation / Gates**

- state must be `TREATMENT_IN_PROGRESS` or approved outpatient short path
- `GATE-DISCHARGE-SAFETY`
- `GATE-NO-BLOCKING-TASKS`
- `GATE-HANDOFF-CLEAR`
- `GATE-DEGRADED-DISCHARGE`

**Success Events**

- `EncounterReadyForDischarge`

**Blocked / Override Events**

- `DischargeBlocked`
- `OverrideRequested`

**Business Outcome Example**

```json
{
  "commandId": "cmd_900",
  "encounterId": "enc_123",
  "transitionType": "MARK_READY_FOR_DISCHARGE",
  "fromState": "TREATMENT_IN_PROGRESS",
  "toState": "READY_FOR_DISCHARGE",
  "outcome": "REQUIRES_OVERRIDE",
  "gateIds": [
    "GATE-DISCHARGE-SAFETY",
    "GATE-NO-BLOCKING-TASKS"
  ],
  "blockingReasons": [
    {
      "code": "UNRESOLVED_MEDICATION_CONFLICT",
      "message": "Medication conflict must be cleared or explicitly overridden.",
      "ownerModule": "safety",
      "severity": "HIGH"
    }
  ],
  "requiredApprovals": [
    {
      "approvalType": "OVERRIDE",
      "requiredRoles": ["DOCTOR"],
      "reason": "safety blocker exists"
    }
  ],
  "emittedEvents": [
    {
      "eventId": "evt_550",
      "eventType": "DischargeBlocked",
      "sourceModule": "encounter"
    },
    {
      "eventId": "evt_551",
      "eventType": "OverrideRequested",
      "sourceModule": "safety"
    }
  ],
  "reconciliationRequired": false,
  "auditReference": "aud_9901",
  "encounterVersion": 8
}
```

### 6.10 Close Encounter

**Endpoint**

`POST /api/v1/encounters/{encounterId}/close`

**Allowed Roles**

- doctor

**Request**

```json
{
  "expectedVersion": 9,
  "closureSummary": "Discharged home after stable review",
  "finalDisposition": "HOME",
  "reason": "encounter complete",
  "actorContext": {
    "actorId": "usr_doc_2",
    "role": "DOCTOR",
    "departmentId": "dep_opd"
  }
}
```

**Validation / Gates**

- state must be `READY_FOR_DISCHARGE`
- `GATE-CLOSURE-SIGNOFF`
- `GATE-AUDIT-COMPLETE`
- `GATE-DEGRADED-CLOSE`

**Success Events**

- `EncounterClosed`

**Blocked / Approval Events**

- `TransitionBlocked`
- `OverrideRequested`

### 6.11 Reopen Encounter

**Endpoint**

`POST /api/v1/encounters/{encounterId}/reopen`

**Allowed Roles**

- doctor
- supervisor
- admin

**Request**

```json
{
  "expectedVersion": 10,
  "targetState": "TREATMENT_IN_PROGRESS",
  "reasonCode": "LATE_CRITICAL_RESULT",
  "reasonText": "Critical lab result arrived after closure",
  "requestedApproverIds": ["usr_doc_3", "usr_admin_1"],
  "actorContext": {
    "actorId": "usr_doc_3",
    "role": "DOCTOR",
    "departmentId": "dep_er"
  }
}
```

**Validation / Gates**

- state must be `CLOSED`
- reason must be valid
- must be within reopen window or require exceptional approval
- `GATE-REOPEN-DUAL-APPROVAL`
- `GATE-REOPEN-REASON`

**Success Events**

- `EncounterReopenRequested`
- `EncounterReopened`

**Business Outcome**

- almost always starts as `REQUIRES_DUAL_APPROVAL` unless approval context has already been satisfied

## 7. Validation Rule Summary

| Command | Required Current State | Key Permission Rule | Key Gates |
|---|---|---|---|
| `openEncounter` | none | registration-capable actor | `GATE-PATIENT-VALID` |
| `checkIn` | `REGISTERED` | receptionist or nurse | `GATE-DEGRADED-MARK` |
| `startAssessment` | `CHECKED_IN` | nurse-led | `GATE-DEGRADED-MARK` |
| `startConsultation` | `UNDER_ASSESSMENT` | nurse or doctor | `GATE-DEGRADED-MARK` |
| `activateOrders` | `UNDER_CONSULTATION` | doctor only | `GATE-ORDER-CONTEXT`, `GATE-DEGRADED-MARK` |
| `startTreatment` | `ORDERS_ACTIVE` | doctor or nurse | `GATE-TREATMENT-READY`, `GATE-DEGRADED-MARK` |
| `requestHandoff` | `TREATMENT_IN_PROGRESS` | currently responsible nurse/doctor | `GATE-HANDOFF-TARGET`, `GATE-HANDOFF-OPEN-TASKS` |
| `acceptHandoff` | `HANDOFF_PENDING` | receiving nurse/doctor only | `GATE-HANDOFF-ACK` |
| `markReadyForDischarge` | `TREATMENT_IN_PROGRESS` or approved outpatient short path | doctor only | `GATE-DISCHARGE-SAFETY`, `GATE-NO-BLOCKING-TASKS`, `GATE-HANDOFF-CLEAR`, `GATE-DEGRADED-DISCHARGE` |
| `closeEncounter` | `READY_FOR_DISCHARGE` | doctor only | `GATE-CLOSURE-SIGNOFF`, `GATE-AUDIT-COMPLETE`, `GATE-DEGRADED-CLOSE` |
| `reopenEncounter` | `CLOSED` | doctor/supervisor/admin | `GATE-REOPEN-DUAL-APPROVAL`, `GATE-REOPEN-REASON` |

## 8. Override and Dual Approval Handoff

When the command result is `REQUIRES_OVERRIDE` or `REQUIRES_DUAL_APPROVAL`, the Encounter API does not complete the transition directly.

Instead:

1. Encounter service emits the blocking and approval-request events.
2. Client is redirected to a Safety workflow.
3. Safety workflow resolves approval and replays the original transition through a protected command path.

### Recommended Future Safety Endpoints

- `POST /api/v1/safety/override-requests`
- `POST /api/v1/safety/override-requests/{requestId}/approve`
- `POST /api/v1/safety/override-requests/{requestId}/deny`

## 9. Error Contract

### Validation Error

```json
{
  "errorCode": "VALIDATION_FAILED",
  "message": "Request body is invalid.",
  "fieldErrors": [
    {
      "field": "targetUserId",
      "message": "targetUserId is required for handoff request."
    }
  ],
  "correlationId": "corr_123"
}
```

### Permission Error

```json
{
  "errorCode": "FORBIDDEN_TRANSITION",
  "message": "Actor role NURSE cannot close encounter.",
  "correlationId": "corr_123"
}
```

### Stale Version Error

```json
{
  "errorCode": "STALE_ENCOUNTER_VERSION",
  "message": "Encounter version 9 does not match expected version 8.",
  "currentVersion": 9,
  "correlationId": "corr_123"
}
```

## 10. Spring Controller Mapping Guidance

Recommended controller signatures:

```java
@RestController
@RequestMapping("/api/v1/encounters")
class EncounterCommandController {

    @PostMapping
    ResponseEntity<CommandResultDto> openEncounter(@RequestBody OpenEncounterRequest request);

    @PostMapping("/{encounterId}/check-in")
    ResponseEntity<CommandResultDto> checkIn(@PathVariable String encounterId, @RequestBody CheckInRequest request, @RequestHeader("If-Match") String ifMatch);

    @PostMapping("/{encounterId}/handoffs")
    ResponseEntity<CommandResultDto> requestHandoff(@PathVariable String encounterId, @RequestBody RequestHandoffRequest request, @RequestHeader("If-Match") String ifMatch);

    @PostMapping("/{encounterId}/discharge-ready")
    ResponseEntity<CommandResultDto> markReadyForDischarge(@PathVariable String encounterId, @RequestBody MarkReadyForDischargeRequest request, @RequestHeader("If-Match") String ifMatch);
}
```

## 11. Frontend Implications

React clients should:

1. call explicit command endpoints for every encounter transition
2. pass optimistic concurrency version
3. interpret `BLOCKED`, `REQUIRES_OVERRIDE`, and `REQUIRES_DUAL_APPROVAL` as workflow states, not generic failures
4. subscribe to event/task updates when available and poll as fallback
5. surface gate-specific blocking messages, not just a single toast

## 12. Immediate Follow-On Artifacts

1. event catalog with payload schemas for every event referenced here
2. role-to-module permission matrix
3. safety override workflow API contract
4. encounter query/read-model contract
