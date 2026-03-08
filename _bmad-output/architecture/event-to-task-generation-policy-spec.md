# Event-to-Task-Generation Policy Spec

## Purpose

This artifact defines how approved v1 domain events generate, update, escalate, and complete tasks inside the `Task Escalation` module.

It is aligned to:

- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)
- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [encounter-command-service-api-contract.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-command-service-api-contract.md)
- [event-catalog-with-payload-schemas.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-catalog-with-payload-schemas.md)
- [java-event-class-map-by-module.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/java-event-class-map-by-module.md)

It is intended to feed:

- Spring `@TransactionalEventListener` task handlers
- `TaskCommandService`, `TaskAssignmentService`, `TaskPrioritizationService`, and `TaskEscalationService`
- task type enums and task metadata design
- SLA timers and overdue schedulers
- clinician, supervisor, and ops workflow behavior

## 1. Normalized Vocabulary

Two trigger names in the synthesis baseline were shorthand and should now be normalized to the approved catalog:

- `SafetyOverrideRequested` -> `OverrideRequested`
- `DegradedModeReconciliationNeeded` -> primarily `ReconciliationRequired`

Additional clarification:

- `UnresolvedReconciliationGapDetected` is not a replacement for `ReconciliationRequired`. It is a follow-on event that escalates or splits remediation work after reconciliation starts.
- `HandoffReassigned` appears in the synthesis notes but is not present in the approved event catalog. For v1, reassignment should update the existing handoff task in place until a dedicated event is added.

## 2. Policy Principles

1. `Task Escalation` is the only module that owns task truth.
2. Cross-module task generation happens only from committed domain events through `@TransactionalEventListener(phase = AFTER_COMMIT)`.
3. Input events may create tasks, update open tasks, escalate open tasks, or complete/cancel tasks. They should not mutate another module's state directly.
4. Every generated task must keep a stable link to the origin event using `originEventId`, `originEventType`, and the natural business key for deduplication.
5. One triggering event should create at most one open task per business purpose unless the policy explicitly requires one task per role.
6. Event consumers must dedupe before creating tasks. The primary dedupe key is always stronger than just event ID so replay and recovery remain safe.
7. If a trigger arrives during `operationalMode=DEGRADED`, task creation still proceeds when the event catalog allows it, but the created task must preserve `reconciliationRequired=true`.
8. Task completion and cancellation rules must be event-driven where possible and user-driven only when the catalog has no canonical resolution event yet.

## 3. Task Type Catalog

Recommended v1 task types:

- `CRITICAL_ORDER_FULFILLMENT`
- `ABNORMAL_LAB_REVIEW`
- `HANDOFF_ACCEPTANCE`
- `OVERRIDE_APPROVAL`
- `DISCHARGE_BLOCKER_RESOLUTION`
- `RECONCILIATION_REVIEW`
- `RECONCILIATION_GAP_REMEDIATION`

Recommended v1 priority enum values:

- `CRITICAL`
- `HIGH`
- `MEDIUM`

Recommended task metadata fields beyond the module baseline:

- `originEventId`
- `originEventType`
- `originModule`
- `originOccurredAt`
- `dedupeKey`
- `encounterArchetype`
- `relatedOrderId`
- `relatedHandoffId`
- `relatedOverrideRequestId`
- `relatedReconciliationJobId`
- `slaPolicyCode`
- `escalationLevel`

## 4. SLA Default Bands

Where the baseline documents specify `immediate` or `workflow SLA` without exact minutes, this spec proposes executable v1 defaults. These defaults are an implementation inference from the baseline, not a source-system fact.

### Default Urgent SLA Bands by Encounter Archetype

| Archetype | Default Urgent SLA | Default Supervisor Escalation Threshold |
|---|---|---|
| `EMERGENCY_VISIT` | 5 minutes | at SLA breach |
| `OUTPATIENT_CONSULTATION` | 10 minutes | at SLA breach |
| `INPATIENT_ADMISSION` | 15 minutes | at SLA breach |

### Default Non-Urgent Resolution Bands

| Use Case | `EMERGENCY_VISIT` | `OUTPATIENT_CONSULTATION` | `INPATIENT_ADMISSION` |
|---|---|---|---|
| discharge blocker resolution | 10 minutes | 15 minutes | 30 minutes |
| reconciliation review after degraded mode | 15 minutes | 30 minutes | 60 minutes |

Rules:

1. If the triggering event already carries a business deadline such as `dueBy`, that deadline wins.
2. If the event is not encounter-scoped, use the closest operational default from the table and record `encounterArchetype=null`.
3. Overdue detection should run on persisted `dueAt`, not by recomputing from event time later.

## 5. Primary Task-Creating Triggers

## 5.1 `CriticalOrderCreated` -> `CRITICAL_ORDER_FULFILLMENT`

- Triggering module/event: `Order Management` / `CriticalOrderCreated`
- Owning module: `Task Escalation`
- Responsible handler: `CriticalOrderCreatedTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignCriticalOrderTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  medication order -> `PHARMACIST` when pharmacy verification is required, otherwise `NURSE`
  lab order -> `LAB_TECHNICIAN`
  any unsupported or ambiguous order type -> responsible department `NURSE` queue with supervisor visibility
- Priority:
  `HIGH` by default
  elevate to `CRITICAL` if `criticalityReason` or `priorityLabel` marks life-threatening urgency
- SLA:
  `dueBy` from event if present
  otherwise use urgent SLA band by encounter archetype
- Dedupe key:
  `critical-order|orderId|orderVersion|eventType`
- Completion conditions:
  responsible operator marks the task complete and order workflow has advanced into acknowledged, in-progress, or fulfilled state
- Cancellation/clear conditions:
  `OrderCancelled`
  superseding replacement task for the same order version is created after controlled reissue
  `EncounterClosed` if the order is no longer actionable and closure is clinically valid
- Escalation chain:
  current assignee queue -> responsible lead -> department supervisor
- Emitted task event:
  `CriticalTaskCreated`

## 5.2 `AbnormalLabResultReceived` -> `ABNORMAL_LAB_REVIEW`

- Triggering module/event: `Order Management` / `AbnormalLabResultReceived`
- Owning module: `Task Escalation`
- Responsible handler: `AbnormalLabResultTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignDoctorReviewTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  current responsible doctor on the encounter
  if no explicit doctor is assigned, route to department on-call doctor queue and add nurse dashboard visibility
- Priority:
  always `CRITICAL`
- SLA:
  urgent SLA band by encounter archetype
  if payload contains a narrower `recommendedReviewWindow`, take the stricter deadline
- Dedupe key:
  `abnormal-lab|orderId|resultReference|abnormalClass`
- Completion conditions:
  doctor records review acknowledgment and resulting clinical disposition
- Cancellation/clear conditions:
  corrected result or administrative revocation by governed workflow
  `EncounterClosed` only when reviewed or explicitly exception-approved
- Escalation chain:
  assigned doctor -> supervising doctor -> nurse dashboard alert + supervisor notification
- Emitted task event:
  `CriticalTaskCreated`

## 5.3 `HandoffPending` -> `HANDOFF_ACCEPTANCE`

- Triggering module/event: `Encounter Lifecycle` / `HandoffPending`
- Owning module: `Task Escalation`
- Responsible handler: `HandoffTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignHandoffTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  assign to `targetUserId` when present
  otherwise assign to queue identified by `targetRole`
- Priority:
  always `HIGH`
  elevate to `CRITICAL` when `urgency` is emergency-critical
- SLA:
  `timeoutAt` from event is authoritative
  fallback if absent:
  `EMERGENCY_VISIT` -> 5 minutes
  `OUTPATIENT_CONSULTATION` -> 10 minutes
  `INPATIENT_ADMISSION` -> 15 minutes
- Dedupe key:
  `handoff-acceptance|handoffId`
- Completion conditions:
  `HandoffAccepted`
- Cancellation/clear conditions:
  explicit handoff withdrawal or reassignment in the handoff workflow
  `EncounterClosed` only if closure happens after administrative cleanup
- Escalation chain:
  receiving user/role -> supervisor
- Emitted task event:
  `CriticalTaskCreated`

## 5.4 `OverrideRequested` -> `OVERRIDE_APPROVAL`

- Triggering module/event: `Safety Controls` / `OverrideRequested`
- Owning module: `Task Escalation`
- Responsible handler: `OverrideApprovalTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignOverrideApprovalTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  create one task per required role in `requiredRoles`
  if `requiredRoles` is empty, default from `overrideType`:
  medication/allergy/order safety -> `PHARMACIST`
  encounter transition/discharge override -> `DOCTOR`
- Priority:
  always `CRITICAL`
- SLA:
  urgent SLA band by encounter archetype when encounter-scoped
  otherwise 15 minutes from `requestedAt`
- Dedupe key:
  `override-approval|overrideRequestId|requiredRole`
- Completion conditions:
  `OverrideGranted` or `OverrideDenied`
- Cancellation/clear conditions:
  originating blocked action is abandoned by the requester
  encounter closes and the override is no longer actionable
- Escalation chain:
  assigned approver queue -> supervisor or departmental lead
- Emitted task event:
  `CriticalTaskCreated`

## 5.5 `DischargeBlocked` -> `DISCHARGE_BLOCKER_RESOLUTION`

- Triggering module/event: `Encounter Lifecycle` / `DischargeBlocked`
- Owning module: `Task Escalation`
- Responsible handler: `DischargeBlockTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignDischargeResolutionTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  current responsible doctor is the assignee of record
  add watcher visibility for nurse and pharmacist/lab queues when blocking codes indicate their domain
- Priority:
  always `HIGH`
  elevate to `CRITICAL` if blocker includes unresolved critical task, severe medication conflict, or urgent discharge context
- SLA:
  non-urgent resolution band by encounter archetype
  if discharge was attempted from emergency workflow, use 10 minutes
- Dedupe key:
  `discharge-block|encounterId|encounterVersion|gateIdsHash`
- Completion conditions:
  `DischargeBlockCleared`
  or a later successful `EncounterReadyForDischarge`
- Cancellation/clear conditions:
  encounter is reopened into an earlier workflow state that invalidates the discharge attempt
  closure path is abandoned and a new discharge evaluation cycle begins
- Escalation chain:
  responsible doctor -> department supervisor
- Emitted task event:
  `CriticalTaskCreated`

## 5.6 `ReconciliationRequired` -> `RECONCILIATION_REVIEW`

- Triggering module/event: `Safety Controls` / `ReconciliationRequired`
- Owning module: `Task Escalation`
- Responsible handler: `ReconciliationTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createTask` -> `TaskAssignmentService.assignReconciliationTask` -> `TaskPrioritizationService.applyPriority`
- Assignee resolution:
  use `ownerHints` when present
  otherwise assign to `ADMIN` or `OPS_OPERATOR` queue with operational owner visibility
  if `scope` is encounter- or order-specific, add the corresponding module owner as watcher
- Priority:
  always `CRITICAL`
- SLA:
  immediate after recovery
  recommended due-at defaults:
  `EMERGENCY_VISIT` -> 15 minutes after `openedAt`
  `OUTPATIENT_CONSULTATION` -> 30 minutes after `openedAt`
  `INPATIENT_ADMISSION` -> 60 minutes after `openedAt`
  non-encounter-scoped ops reconciliation -> 30 minutes after `openedAt`
- Dedupe key:
  `reconciliation-review|reconciliationJobId`
- Completion conditions:
  `ReconciliationCompleted`
- Cancellation/clear conditions:
  none in normal flow
  only supervisor/admin cancellation with audit reason if the reconciliation job was opened in error
- Escalation chain:
  assigned admin or ops queue -> ops lead -> admin + audit review visibility
- Emitted task event:
  `CriticalTaskCreated`

## 5.7 `UnresolvedReconciliationGapDetected` -> `RECONCILIATION_GAP_REMEDIATION`

- Triggering module/event: `Safety Controls` / `UnresolvedReconciliationGapDetected`
- Owning module: `Task Escalation`
- Responsible handler: `ReconciliationGapTaskPolicyHandler`
- Primary service flow:
  `TaskCommandService.createOrEscalateTask` -> `TaskAssignmentService.assignGapRemediationTask` -> `TaskEscalationService.escalateIfNeeded`
- Assignee resolution:
  route from `gapCode` and `affectedEntityRefs`
  encounter state mismatch -> `DOCTOR` or encounter supervisor
  order discrepancy -> `PHARMACIST` or `LAB_TECHNICIAN` depending on order type
  operational data gap -> `ADMIN` or `OPS_OPERATOR`
- Priority:
  `CRITICAL` for severe gaps
  `HIGH` for contained but unresolved discrepancies
- SLA:
  use the stricter of:
  remaining time on parent reconciliation task
  15 minutes from `detectedAt`
- Dedupe key:
  `reconciliation-gap|reconciliationJobId|gapCode`
- Completion conditions:
  gap is explicitly resolved within the reconciliation workflow and parent reconciliation task can complete
- Cancellation/clear conditions:
  gap is determined to be false positive and closed with audit reason
- Escalation chain:
  module owner -> ops lead -> admin + audit review
- Emitted task event:
  `CriticalTaskCreated` when a new remediation task is created
  `TaskEscalated` when the parent reconciliation task is escalated instead

## 6. Secondary Event Reactions on Existing Tasks

These events usually update or resolve existing tasks rather than create new ones.

| Event | Task Policy Reaction |
|---|---|
| `HandoffAcknowledgmentMissing` | escalate the open `HANDOFF_ACCEPTANCE` task to supervisor; if no open task exists, create a supervisor-owned `HANDOFF_ACCEPTANCE` recovery task |
| `HandoffAccepted` | complete the open `HANDOFF_ACCEPTANCE` task |
| `OrderCancelled` | cancel open `CRITICAL_ORDER_FULFILLMENT` tasks for that order |
| `OverrideGranted` | complete all open `OVERRIDE_APPROVAL` tasks for the same `overrideRequestId` |
| `OverrideDenied` | complete all open `OVERRIDE_APPROVAL` tasks as denied/closed |
| `DischargeBlockCleared` | complete the open `DISCHARGE_BLOCKER_RESOLUTION` task when all blocking gates referenced by the task are cleared |
| `ReconciliationCompleted` | complete the open `RECONCILIATION_REVIEW` task and any open `RECONCILIATION_GAP_REMEDIATION` subtasks |
| `EncounterClosed` | cancel any still-open encounter-scoped tasks that are no longer clinically actionable, except unresolved reconciliation tasks |
| `EncounterReopened` | reopen or regenerate blocked-clinical tasks only through explicit policy, not automatically for every prior closed task |

## 7. Dedupe and Idempotency Rules

### Event Consumption

Each task policy listener should store:

- `originEventId`
- `originEventType`
- `dedupeKey`
- `taskType`

Before creating a task, the listener should check for an existing non-terminal task with the same `dedupeKey`.

### Policy Rules

1. Event replay with the same `eventId` must be a no-op.
2. Event replay with a new `eventId` but the same business key must not create a duplicate open task.
3. A task may be regenerated only after the prior task is terminal and the business key materially changes.
4. Escalation events should never create duplicate escalations for the same `taskId + escalationLevel`.

## 8. Spring Handler and Service Design

Recommended package structure:

- `<root>.modules.task.application.generation`
  `TaskGenerationPolicyService`, `TaskGenerationPolicyServiceImpl`

- `<root>.modules.task.application.generation.handlers`
  `CriticalOrderCreatedTaskPolicyHandler`
  `AbnormalLabResultTaskPolicyHandler`
  `HandoffTaskPolicyHandler`
  `OverrideApprovalTaskPolicyHandler`
  `DischargeBlockTaskPolicyHandler`
  `ReconciliationTaskPolicyHandler`
  `ReconciliationGapTaskPolicyHandler`

- `<root>.modules.task.application.assignment`
  assignee resolution helpers and owner-routing policy

- `<root>.modules.task.application.sla`
  `TaskSlaPolicyService`

- `<root>.modules.task.application.lifecycle`
  task completion, cancellation, and escalation policies

Recommended event listener shape:

```java
@Component
class CriticalOrderCreatedTaskPolicyHandler {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CriticalOrderCreatedEvent event) {
        // Dedupe by business key before create
        // Resolve assignee and dueAt
        // Create task and emit CriticalTaskCreated
    }
}
```

Recommended policy interface:

```java
public interface TaskGenerationPolicyService {
    Optional<TaskDraft> onCriticalOrderCreated(CriticalOrderCreatedEvent event);
    Optional<TaskDraft> onAbnormalLabResultReceived(AbnormalLabResultReceivedEvent event);
    Optional<TaskDraft> onHandoffPending(HandoffPendingEvent event);
    List<TaskDraft> onOverrideRequested(OverrideRequestedEvent event);
    Optional<TaskDraft> onDischargeBlocked(DischargeBlockedEvent event);
    Optional<TaskDraft> onReconciliationRequired(ReconciliationRequiredEvent event);
    TaskReaction onUnresolvedReconciliationGapDetected(UnresolvedReconciliationGapDetectedEvent event);
}
```

## 9. Output Events from Task Escalation

The `Task Escalation` module should emit:

- `CriticalTaskCreated`
  when a new critical task is created from one of the primary triggers

- `CriticalTaskOverdue`
  when a scheduler detects the task has passed `dueAt`

- `TaskEscalated`
  when responsibility or visibility moves to lead, supervisor, or admin

- `TaskCompleted`
  when the task reaches terminal completion through user action or event-driven closure

Recommended source mapping:

| Task Policy Action | Emitted Task Event |
|---|---|
| create new critical task | `CriticalTaskCreated` |
| detect missed SLA | `CriticalTaskOverdue` |
| raise escalation level | `TaskEscalated` |
| terminal completion | `TaskCompleted` |

## 10. Open Baseline Gaps

These gaps exist in the source artifacts and should remain explicit:

1. `HandoffReassigned` is referenced in synthesis but not defined in the approved event catalog.
2. The catalog does not yet define a dedicated event for corrected or revoked lab results, so abnormal-lab task cancellation remains policy-driven rather than fully event-driven.
3. Discharge blocker lifecycle is modeled with `DischargeBlocked` and `DischargeBlockCleared`, but blocker-level subevents are not yet cataloged, so v1 uses gate-hash dedupe rather than one task per blocker code.
4. Reconciliation task routing relies partly on `ownerHints` and `gapCode` interpretation, which should be tightened in a later reconciliation rule catalog.

