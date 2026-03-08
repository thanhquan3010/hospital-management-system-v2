# Encounter State Machine and Archetype Policy Matrix

## Purpose

This document defines the v1 encounter workflow model for the modular monolith.

It is structured to feed:

- Spring domain model design
- application service contracts
- later internal or HTTP API contracts
- event payload and ownership design

It assumes the bounded modules defined in [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md).

## 1. Core Domain Types

### EncounterArchetype

```java
public enum EncounterArchetype {
    OUTPATIENT_CONSULTATION,
    EMERGENCY_VISIT,
    INPATIENT_ADMISSION
}
```

### Shared EncounterState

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

### TransitionPolicyOutcome

```java
public enum TransitionPolicyOutcome {
    ALLOW,
    BLOCK,
    REQUIRE_OVERRIDE,
    REQUIRE_DUAL_APPROVAL
}
```

### OperationalMode

`OperationalMode` is not an encounter state. It is a cross-cutting safety context evaluated during transitions.

```java
public enum OperationalMode {
    NORMAL,
    DEGRADED
}
```

### Recommended Aggregate Root Shape

```java
public final class Encounter {
    private EncounterId id;
    private PatientId patientId;
    private EncounterArchetype archetype;
    private EncounterState state;
    private OperationalModeSnapshot operationalModeSnapshot;
    private boolean closed;
}
```

## 2. State Intent

| State | Intent | Owning Module |
|---|---|---|
| `REGISTERED` | Encounter exists and is linked to a valid patient identity | `Encounter Lifecycle` |
| `CHECKED_IN` | Patient has arrived and operational intake is complete enough to begin care flow | `Encounter Lifecycle` |
| `UNDER_ASSESSMENT` | Initial triage, intake assessment, or nursing evaluation is in progress | `Encounter Lifecycle` |
| `UNDER_CONSULTATION` | Clinician consultation/decision-making is active | `Encounter Lifecycle` |
| `ORDERS_ACTIVE` | Encounter has active orders requiring tracking or fulfillment | `Encounter Lifecycle` owns state, `Order Management` owns orders |
| `TREATMENT_IN_PROGRESS` | Treatment or execution phase is underway | `Encounter Lifecycle` |
| `HANDOFF_PENDING` | Responsibility transfer is requested and awaiting acceptance | `Encounter Lifecycle` |
| `READY_FOR_DISCHARGE` | Encounter passed workflow progression and is waiting for accountable closure | `Encounter Lifecycle` |
| `CLOSED` | Encounter is complete and no ordinary transitions may occur | `Encounter Lifecycle` |

## 3. Transition Command Catalog

These should map cleanly to Spring application services.

| Command | Typical From | Typical To | Primary Owner |
|---|---|---|---|
| `OpenEncounterCommand` | none | `REGISTERED` | `Encounter Lifecycle` |
| `CheckInEncounterCommand` | `REGISTERED` | `CHECKED_IN` | `Encounter Lifecycle` |
| `StartAssessmentCommand` | `CHECKED_IN` | `UNDER_ASSESSMENT` | `Encounter Lifecycle` |
| `StartConsultationCommand` | `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `Encounter Lifecycle` |
| `ActivateOrdersCommand` | `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `Encounter Lifecycle` + `Order Management` |
| `StartTreatmentCommand` | `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` |
| `RequestHandoffCommand` | `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `Encounter Lifecycle` |
| `AcceptHandoffCommand` | `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` |
| `MarkReadyForDischargeCommand` | `TREATMENT_IN_PROGRESS` or approved short path | `READY_FOR_DISCHARGE` | `Encounter Lifecycle` |
| `CloseEncounterCommand` | `READY_FOR_DISCHARGE` | `CLOSED` | `Encounter Lifecycle` |
| `ReopenEncounterCommand` | `CLOSED` | archetype-specific target | `Encounter Lifecycle` + `Safety Controls` |

## 4. Shared State Machine Rules

### Shared Allowed Transitions

These transitions exist across v1, subject to archetype-specific policy.

| From | To | Command | Base Policy |
|---|---|---|---|
| none | `REGISTERED` | `OpenEncounterCommand` | `ALLOW` |
| `REGISTERED` | `CHECKED_IN` | `CheckInEncounterCommand` | `ALLOW` |
| `CHECKED_IN` | `UNDER_ASSESSMENT` | `StartAssessmentCommand` | `ALLOW` |
| `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `StartConsultationCommand` | `ALLOW` |
| `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `ActivateOrdersCommand` | `ALLOW` |
| `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `StartTreatmentCommand` | `ALLOW` |
| `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `RequestHandoffCommand` | `ALLOW` |
| `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `AcceptHandoffCommand` | `ALLOW` |
| `TREATMENT_IN_PROGRESS` | `READY_FOR_DISCHARGE` | `MarkReadyForDischargeCommand` | `ALLOW` |
| `READY_FOR_DISCHARGE` | `CLOSED` | `CloseEncounterCommand` | `ALLOW` |
| `CLOSED` | archetype-specific reopen target | `ReopenEncounterCommand` | `REQUIRE_DUAL_APPROVAL` |

### Shared Blocked Transitions

These should be blocked universally in v1 unless a future policy explicitly adds support.

| Blocked Transition | Reason | Owner |
|---|---|---|
| `REGISTERED -> UNDER_CONSULTATION` | Intake/assessment path cannot be skipped by default | `Encounter Lifecycle` |
| `CHECKED_IN -> ORDERS_ACTIVE` | Consultation context required before activating orders | `Encounter Lifecycle` |
| `HANDOFF_PENDING -> READY_FOR_DISCHARGE` | Responsibility must be accepted before discharge progression | `Encounter Lifecycle` |
| `any non-READY_FOR_DISCHARGE -> CLOSED` | Closure without discharge checkpoint is unsafe | `Encounter Lifecycle` + `Safety Controls` |
| `CLOSED -> any state without dual approval` | Reopening is exceptional | `Encounter Lifecycle` + `Safety Controls` |
| any backward transition not explicitly listed | Prevents ambiguous workflow reversal | `Encounter Lifecycle` |

## 5. Archetype Policy Matrix

This matrix captures where outpatient, emergency, and inpatient differ.

### 5.1 Core Transition Policy Matrix

| Transition | Outpatient Consultation | Emergency Visit | Inpatient Admission | Owner Module | Primary Events |
|---|---|---|---|---|---|
| `REGISTERED -> CHECKED_IN` | required | required, high urgency SLA | required | `Encounter Lifecycle` | `EncounterOpened`, `EncounterCheckedIn` |
| `CHECKED_IN -> UNDER_ASSESSMENT` | allowed, may be brief | required and urgent | required | `Encounter Lifecycle` | `EncounterAssessmentStarted` |
| `UNDER_ASSESSMENT -> UNDER_CONSULTATION` | required | required | required | `Encounter Lifecycle` | `EncounterConsultationStarted` |
| `UNDER_CONSULTATION -> ORDERS_ACTIVE` | allowed when orders needed | common and time-sensitive | common | `Encounter Lifecycle` + `Order Management` | `EncounterOrdersActivated`, `OrderCreated` |
| `ORDERS_ACTIVE -> TREATMENT_IN_PROGRESS` | optional if in-visit treatment is needed | common | common and often long-lived | `Encounter Lifecycle` | `EncounterTreatmentStarted` |
| `TREATMENT_IN_PROGRESS -> HANDOFF_PENDING` | blocked by default; allowed only for internal transfer/referral | allowed and monitored strictly | allowed and common | `Encounter Lifecycle` | `HandoffPending` |
| `HANDOFF_PENDING -> TREATMENT_IN_PROGRESS` | allowed on explicit acceptance | allowed on explicit acceptance | allowed on explicit acceptance; may repeat many times | `Encounter Lifecycle` | `HandoffAccepted`, `EncounterTreatmentResumed` |
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | allowed after safety checks | allowed after stronger emergency completion checks | allowed after discharge-readiness workflow | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `READY_FOR_DISCHARGE -> CLOSED` | allowed with accountable clinician sign-off | allowed with accountable clinician sign-off | allowed with discharge sign-off and final review | `Encounter Lifecycle` + `Safety Controls` | `EncounterClosed` |
| `CLOSED -> target reopen state` | target `UNDER_CONSULTATION` | target `TREATMENT_IN_PROGRESS` | target `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` + `Safety Controls` | `EncounterReopenRequested`, `EncounterReopened` |

### 5.2 Archetype-Specific Shortcuts and Constraints

| Policy | Outpatient Consultation | Emergency Visit | Inpatient Admission | Owner | Events |
|---|---|---|---|---|---|
| `UNDER_CONSULTATION -> READY_FOR_DISCHARGE` | allowed if no active orders, no administered treatment, and no blockers | blocked | blocked | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `ORDERS_ACTIVE -> READY_FOR_DISCHARGE` | allowed if orders are take-home or external follow-up only | blocked by default | blocked by default | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| repeated `TREATMENT_IN_PROGRESS <-> HANDOFF_PENDING` | uncommon | allowed | expected and common | `Encounter Lifecycle` + `Task Escalation` | `HandoffPending`, `HandoffAccepted`, `CriticalTaskOverdue` |
| emergency critical order escalation | not special | immediate action required | standard inpatient urgency rules | `Order Management` + `Safety Controls` + `Task Escalation` | `CriticalOrderCreated`, `OrderImmediateActionRequired` |

## 6. Transition Rule Table

This is the closest form to a Spring policy catalog.

| Rule ID | Command | From | To | Policy Outcome | Gate IDs | Owning Rule Module | Supporting Modules | Events Emitted |
|---|---|---|---|---|---|---|---|---|
| `ENC-001` | `OpenEncounterCommand` | none | `REGISTERED` | `ALLOW` | `GATE-PATIENT-VALID` | `Encounter Lifecycle` | `Patient Identity`, `Audit/Event Ledger` | `EncounterOpened` |
| `ENC-002` | `CheckInEncounterCommand` | `REGISTERED` | `CHECKED_IN` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterCheckedIn` |
| `ENC-003` | `StartAssessmentCommand` | `CHECKED_IN` | `UNDER_ASSESSMENT` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterAssessmentStarted` |
| `ENC-004` | `StartConsultationCommand` | `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterConsultationStarted` |
| `ENC-005` | `ActivateOrdersCommand` | `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `ALLOW` | `GATE-ORDER-CONTEXT`, `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Order Management`, `Safety Controls`, `Audit/Event Ledger` | `EncounterOrdersActivated`, `OrderWorkflowEnabled` |
| `ENC-006` | `StartTreatmentCommand` | `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `ALLOW` | `GATE-TREATMENT-READY`, `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Order Management`, `Safety Controls`, `Audit/Event Ledger` | `EncounterTreatmentStarted` |
| `ENC-007` | `RequestHandoffCommand` | `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `ALLOW` | `GATE-HANDOFF-TARGET`, `GATE-HANDOFF-OPEN-TASKS` | `Encounter Lifecycle` | `Task Escalation`, `Safety Controls`, `Audit/Event Ledger` | `HandoffPending` |
| `ENC-008` | `AcceptHandoffCommand` | `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `ALLOW` | `GATE-HANDOFF-ACK` | `Encounter Lifecycle` | `Task Escalation`, `Audit/Event Ledger` | `HandoffAccepted`, `EncounterTreatmentResumed` |
| `ENC-009` | `MarkReadyForDischargeCommand` | `TREATMENT_IN_PROGRESS` | `READY_FOR_DISCHARGE` | `ALLOW` | `GATE-DISCHARGE-SAFETY`, `GATE-NO-BLOCKING-TASKS`, `GATE-HANDOFF-CLEAR`, `GATE-DEGRADED-DISCHARGE` | `Encounter Lifecycle` | `Safety Controls`, `Task Escalation`, `Order Management`, `Audit/Event Ledger` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `ENC-010` | `CloseEncounterCommand` | `READY_FOR_DISCHARGE` | `CLOSED` | `ALLOW` | `GATE-CLOSURE-SIGNOFF`, `GATE-AUDIT-COMPLETE`, `GATE-DEGRADED-CLOSE` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterClosed` |
| `ENC-011` | `ReopenEncounterCommand` | `CLOSED` | policy target | `REQUIRE_DUAL_APPROVAL` | `GATE-REOPEN-DUAL-APPROVAL`, `GATE-REOPEN-REASON` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterReopenRequested`, `EncounterReopened` |

## 7. Safety Gate Catalog

These are explicit policy checks that should become services or domain policies.

| Gate ID | Purpose | Policy | Owner Module | Supporting Modules | Failure Event |
|---|---|---|---|---|---|
| `GATE-PATIENT-VALID` | Encounter may open only for a valid canonical patient | `BLOCK` | `Patient Identity` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-HANDOFF-TARGET` | Handoff requires explicit receiving role/user target | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `TransitionBlocked` |
| `GATE-HANDOFF-OPEN-TASKS` | Handoff creates/updates accountability tasks | `BLOCK` if accountability context absent | `Task Escalation` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-HANDOFF-ACK` | Handoff cannot complete without explicit acceptance | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `HandoffAcknowledgmentMissing`, `TransitionBlocked` |
| `GATE-DISCHARGE-SAFETY` | Safety blockers, unresolved medication/allergy/order conflicts must be cleared | `BLOCK` or `REQUIRE_OVERRIDE` | `Safety Controls` | `Order Management` | `DischargeBlocked` |
| `GATE-NO-BLOCKING-TASKS` | Critical care tasks must be complete or explicitly overridden | `BLOCK` or `REQUIRE_OVERRIDE` | `Task Escalation` | `Safety Controls` | `DischargeBlocked`, `CriticalTaskOverdue` |
| `GATE-HANDOFF-CLEAR` | No open pending handoff on discharge path | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `DischargeBlocked` |
| `GATE-CLOSURE-SIGNOFF` | Closure requires accountable clinician sign-off | `BLOCK` | `Encounter Lifecycle` | `Safety Controls` | `TransitionBlocked` |
| `GATE-AUDIT-COMPLETE` | Closure requires durable audit append success | `BLOCK` | `Audit/Event Ledger` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-REOPEN-DUAL-APPROVAL` | Reopen requires doctor + admin/supervisor approval | `REQUIRE_DUAL_APPROVAL` | `Safety Controls` | `Encounter Lifecycle` | `OverrideDenied` |
| `GATE-REOPEN-REASON` | Reopen reason is mandatory and traceable | `BLOCK` | `Safety Controls` | `Audit/Event Ledger` | `TransitionBlocked` |
| `GATE-ORDER-CONTEXT` | Orders may activate only with valid encounter and actor context | `BLOCK` | `Order Management` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-TREATMENT-READY` | Treatment should not start without active relevant orders or treatment plan | `BLOCK` | `Encounter Lifecycle` | `Order Management` | `TransitionBlocked` |
| `GATE-DEGRADED-MARK` | Transition during degraded mode is allowed only if visibly marked for later reconciliation | `ALLOW` with mandatory marker | `Safety Controls` | `Audit/Event Ledger` | `TransitionMarkedForReconciliation` |
| `GATE-DEGRADED-DISCHARGE` | Discharge progression in degraded mode is restricted | `REQUIRE_OVERRIDE` | `Safety Controls` | `Encounter Lifecycle`, `Audit/Event Ledger` | `TransitionBlocked`, `OverrideRequested` |
| `GATE-DEGRADED-CLOSE` | Encounter closure in degraded mode is strongly restricted | `REQUIRE_DUAL_APPROVAL` | `Safety Controls` | `Encounter Lifecycle`, `Audit/Event Ledger` | `TransitionBlocked`, `OverrideRequested` |

## 8. Override and Dual Approval Matrix

| Transition | Trigger | Outcome | Required Actors | Owner | Events |
|---|---|---|---|---|---|
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | unresolved safety blocker | `REQUIRE_OVERRIDE` | attending doctor | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied`, `DischargeBlocked` |
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | unresolved critical task or forced discharge | `REQUIRE_DUAL_APPROVAL` when forced discharge policy applies | attending doctor + department admin | `Safety Controls` + `Task Escalation` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| `READY_FOR_DISCHARGE -> CLOSED` | degraded mode active | `REQUIRE_DUAL_APPROVAL` | clinician + admin/supervisor | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| `CLOSED -> target reopen state` | any reopen | `REQUIRE_DUAL_APPROVAL` | doctor + admin/supervisor | `Safety Controls` | `EncounterReopenRequested`, `OverrideGranted` or `OverrideDenied`, `EncounterReopened` |
| any protected order modification during `TREATMENT_IN_PROGRESS` | high-risk medication/order change | `REQUIRE_OVERRIDE` or `REQUIRE_DUAL_APPROVAL` per safety rule | doctor or doctor + pharmacist | `Safety Controls` + `Order Management` | `OrderModificationBlocked`, `OverrideRequested`, `OverrideGranted` |

## 9. Degraded Mode Policy

Degraded mode is a safety context, not an encounter state.

### Allowed During Degraded Mode

| Transition | Policy | Reason | Owner | Events |
|---|---|---|---|---|
| `REGISTERED -> CHECKED_IN` | `ALLOW` with reconciliation marker | intake cannot stop completely | `Safety Controls` + `Encounter Lifecycle` | `DegradedModeEntered`, `TransitionMarkedForReconciliation`, `EncounterCheckedIn` |
| `CHECKED_IN -> UNDER_ASSESSMENT` | `ALLOW` with reconciliation marker | urgent care flow must continue | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterAssessmentStarted` |
| `UNDER_ASSESSMENT -> UNDER_CONSULTATION` | `ALLOW` with reconciliation marker | consultation cannot be blocked by noncritical degradation | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterConsultationStarted` |
| `UNDER_CONSULTATION -> ORDERS_ACTIVE` | `ALLOW` only if essential order workflow is available; otherwise `BLOCK` | prevents silent order loss | `Safety Controls` + `Order Management` | `TransitionMarkedForReconciliation` or `TransitionBlocked` |
| `ORDERS_ACTIVE -> TREATMENT_IN_PROGRESS` | `ALLOW` with reconciliation marker | treatment may need to proceed while records are reconciled later | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterTreatmentStarted` |
| `TREATMENT_IN_PROGRESS -> HANDOFF_PENDING` | `ALLOW` with reconciliation marker | patient responsibility transfer may still be required | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `HandoffPending` |
| `HANDOFF_PENDING -> TREATMENT_IN_PROGRESS` | `ALLOW` with reconciliation marker | explicit acceptance still required | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `HandoffAccepted` |

### Restricted During Degraded Mode

| Transition | Policy | Reason | Owner | Events |
|---|---|---|---|---|
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | `REQUIRE_OVERRIDE` | discharge in degraded mode increases safety risk | `Safety Controls` | `OverrideRequested`, `DischargeBlocked` or `EncounterReadyForDischarge` |
| `READY_FOR_DISCHARGE -> CLOSED` | `REQUIRE_DUAL_APPROVAL` | closure while degraded can hide unresolved reconciliation gaps | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| any transition when reconciliation gap is unresolved and policy says stop | `BLOCK` | prevents unsafe progression on missing data | `Safety Controls` | `UnresolvedReconciliationGapDetected`, `TransitionBlocked` |

## 10. Event Emission Model by Transition

This is the event contract shape implied by the state machine.

| Transition | Primary Domain Event | Secondary Events | Event Owner |
|---|---|---|---|
| open encounter | `EncounterOpened` | `AuditEventAppended` | `Encounter Lifecycle` |
| check in | `EncounterCheckedIn` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| start assessment | `EncounterAssessmentStarted` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| start consultation | `EncounterConsultationStarted` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| activate orders | `EncounterOrdersActivated` | `OrderWorkflowEnabled` | `Encounter Lifecycle` |
| start treatment | `EncounterTreatmentStarted` | `CriticalOrderCreated` may already exist from `Order Management` | `Encounter Lifecycle` |
| request handoff | `HandoffPending` | `TaskCreated`, `HandoffAcknowledgmentTimerStarted` | `Encounter Lifecycle` |
| accept handoff | `HandoffAccepted` | `EncounterTreatmentResumed` | `Encounter Lifecycle` |
| ready for discharge | `EncounterReadyForDischarge` | `DischargeBlocked`, `OverrideRequested`, `OverrideGranted` | `Encounter Lifecycle` with `Safety Controls` decisions |
| close encounter | `EncounterClosed` | `AuditEventAppended` | `Encounter Lifecycle` |
| reopen encounter | `EncounterReopenRequested`, `EncounterReopened` | `OverrideGranted` or `OverrideDenied` | `Encounter Lifecycle` with `Safety Controls` decisions |

## 11. Recommended Spring Domain Model Interfaces

### Encounter Aggregate

```java
public interface EncounterTransitionPolicy {
    TransitionDecision evaluate(Encounter encounter, TransitionRequest request, TransitionContext context);
}
```

```java
public record TransitionRequest(
    TransitionType type,
    EncounterState from,
    EncounterState to,
    EncounterArchetype archetype,
    ActorId actorId,
    String reason
) {}
```

```java
public record TransitionContext(
    OperationalMode operationalMode,
    boolean hasBlockingSafetyIssues,
    boolean hasBlockingCriticalTasks,
    boolean hasPendingHandoff,
    boolean hasRequiredDualApproval,
    boolean auditAppendAvailable
) {}
```

```java
public record TransitionDecision(
    TransitionPolicyOutcome outcome,
    List<String> gateIds,
    List<String> emittedEvents
) {}
```

### Application Service Shape

```java
public interface EncounterCommandService {
    TransitionResult checkIn(CheckInEncounterCommand command);
    TransitionResult startAssessment(StartAssessmentCommand command);
    TransitionResult startConsultation(StartConsultationCommand command);
    TransitionResult activateOrders(ActivateOrdersCommand command);
    TransitionResult startTreatment(StartTreatmentCommand command);
    TransitionResult requestHandoff(RequestHandoffCommand command);
    TransitionResult acceptHandoff(AcceptHandoffCommand command);
    TransitionResult markReadyForDischarge(MarkReadyForDischargeCommand command);
    TransitionResult closeEncounter(CloseEncounterCommand command);
    TransitionResult reopenEncounter(ReopenEncounterCommand command);
}
```

## 12. API Contract Implications

These rules imply that later APIs should expose:

- explicit transition commands rather than generic `PATCH state`
- transition failure responses with gate IDs and blocking reasons
- override and dual-approval workflows as explicit commands/resources
- event IDs and audit references in success responses for protected transitions

### Recommended Response Shape

```json
{
  "encounterId": "enc_123",
  "fromState": "TREATMENT_IN_PROGRESS",
  "toState": "READY_FOR_DISCHARGE",
  "outcome": "REQUIRE_OVERRIDE",
  "gateIds": ["GATE-DISCHARGE-SAFETY", "GATE-NO-BLOCKING-TASKS"],
  "emittedEvents": ["OverrideRequested", "DischargeBlocked"]
}
```

## 13. Immediate Next Follow-On Artifacts

1. command-by-command API contract draft for `EncounterCommandService`
2. event catalog with payload schemas for the events listed above
3. role-to-transition permission matrix
4. PostgreSQL table ownership map for encounter, handoff, discharge review, and transition history
