# Event Catalog with Payload Schemas

## Purpose

This document defines the v1 event catalog for the encounter-centered modular monolith.

It is aligned to:

- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [encounter-state-machine-and-archetype-policy-matrix.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-state-machine-and-archetype-policy-matrix.md)
- [encounter-command-service-api-contract.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-command-service-api-contract.md)
- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)

This catalog is intended to feed:

- Spring domain event classes
- internal event handlers
- audit/event ledger storage
- notification routing
- task generation rules
- future websocket/subscription contracts

## Scope Note

Earlier drafts used the shorthand event `DegradedModeReconciled`.

This catalog replaces that shorthand with two explicit events:

- `DegradedModeCleared`
- `ReconciliationCompleted`

That split is more useful for API, audit, and operational handling.

## 1. Base Event Envelope

Every event should follow a stable envelope.

```json
{
  "eventId": "evt_123",
  "eventType": "EncounterCheckedIn",
  "schemaVersion": 1,
  "occurredAt": "2026-03-09T01:00:00Z",
  "emittedAt": "2026-03-09T01:00:00Z",
  "sourceModule": "encounter",
  "actorSourceType": "HUMAN",
  "actorId": "usr_123",
  "actorRole": "NURSE",
  "departmentId": "dep_er",
  "correlationId": "corr_123",
  "causationCommandId": "cmd_123",
  "causationEventId": null,
  "operationalMode": "NORMAL",
  "reconciliationRequired": false,
  "refs": {
    "encounterId": "enc_123",
    "patientId": "pat_123",
    "orderId": null,
    "taskId": null,
    "handoffId": null,
    "overrideRequestId": null,
    "degradedSessionId": null,
    "reconciliationJobId": null
  },
  "payload": {}
}
```

## 2. Shared Field Rules

### Required on All Events

- `eventId`
- `eventType`
- `schemaVersion`
- `occurredAt`
- `emittedAt`
- `sourceModule`
- `actorSourceType`
- `actorId` or system/integration actor token
- `actorRole`
- `correlationId`
- `operationalMode`
- `reconciliationRequired`

### Required on Some Events

- `departmentId`
- `causationCommandId`
- `causationEventId`
- all entity refs inside `refs`

### Actor Source Types

```java
public enum ActorSourceType {
    HUMAN,
    SYSTEM,
    INTEGRATION
}
```

### Correlation / Causation Rules

- `correlationId` is required on every event and flows from the user/API request or system job.
- `causationCommandId` is required for command-originated events.
- `causationEventId` is required for derived events emitted in reaction to another event.
- A derived event may contain both `causationCommandId` and `causationEventId` when traceability to both the initiating command and triggering event is useful.

### Operational Mode Rules

- `operationalMode` is always required.
- If `operationalMode=DEGRADED`, the event should also set `reconciliationRequired=true` whenever later audit/reconciliation work is expected.

### Related Entity Reference Rules

- `encounterId` is required for all encounter-centered workflow events.
- `patientId` is required for all clinically meaningful events except purely system-level events with no patient scope.
- `orderId` is required for order and order-derived safety events.
- `taskId` is required for task lifecycle events.
- `handoffId` is required for handoff lifecycle events.
- `overrideRequestId` is required for override lifecycle events.
- `degradedSessionId` is required for degraded-mode lifecycle events.
- `reconciliationJobId` is required for reconciliation lifecycle events.

## 3. Classification Rules

### Action Class

- `IMMEDIATE_ACTION`: downstream consumers should act within workflow or safety SLA.
- `OBSERVATIONAL`: downstream consumers may process asynchronously without immediate user interruption.

### Audit Sensitivity

- `HIGH`: legally/clinically sensitive; must be retained with strong integrity guarantees.
- `MEDIUM`: operationally important; still retained and reviewable.

### Retention Significance

- `CLINICAL_AUDIT_7Y_PLUS`: retain with clinical/legal history.
- `SECURITY_AUDIT_7Y_PLUS`: retain with security/compliance history.
- `OPERATIONAL_SAFETY_7Y_PLUS`: retain due to patient-safety implications.
- `STANDARD_OPERATIONAL_1Y`: used only for lower-risk events.

### Idempotency and Deduplication Baseline

- Producers must guarantee each event instance has a unique `eventId`.
- Consumers must dedupe primarily by `eventId`.
- Producers should also use a natural dedupe key:
  - encounter events: `encounterId + encounterVersion + eventType`
  - order events: `orderId + orderVersion + eventType`
  - task events: `taskId + taskVersion + eventType`
  - handoff events: `handoffId + eventType`
  - override events: `overrideRequestId + decisionVersion + eventType`
  - degraded/reconciliation events: `degradedSessionId` or `reconciliationJobId` + `eventType`

## 4. Event Catalog

## 4.1 Encounter Lifecycle Events

### `EncounterOpened`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a new encounter has been created for a valid patient and entered the workflow in `REGISTERED`
- Emitted when: `OpenEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `archetype`, `toState`, `openedAt`
- Optional payload fields: `reason`, `sourceChannel`, `registrationSource`
- Actor/system source rules: human actor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: `operationalMode` required, usually `NORMAL`
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, `Audit/Event Ledger`, encounter read models
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterCheckedIn`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: patient arrival has been acknowledged and the encounter has moved to `CHECKED_IN`
- Emitted when: `CheckInEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `checkedInAt`
- Optional payload fields: `arrivalMethod`, `notes`
- Actor/system source rules: human actor; receptionist or nurse typically
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded transitions must set `reconciliationRequired=true`
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter projections, `Audit/Event Ledger`, queue dashboards
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterAssessmentStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: intake/triage assessment has started
- Emitted when: `StartAssessmentCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `assessmentStartedAt`
- Optional payload fields: `assessmentType`, `notes`
- Actor/system source rules: human actor, typically nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded transitions must be marked
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterConsultationStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: clinician consultation has become the active encounter phase
- Emitted when: `StartConsultationCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `consultationStartedAt`
- Optional payload fields: `consultingRole`, `notes`
- Actor/system source rules: human actor, nurse or doctor
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterOrdersActivated`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the encounter has entered an order-capable workflow phase and order handling is now active
- Emitted when: `ActivateOrdersCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `activatedAt`, `initialOrderScope`
- Optional payload fields: `activationReason`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded mode may mark reconciliation
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, encounter projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterTreatmentStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the encounter is now in active treatment execution
- Emitted when: `StartTreatmentCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `treatmentStartedAt`
- Optional payload fields: `treatmentIntent`, `notes`
- Actor/system source rules: human actor, doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Task Escalation`, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `HandoffPending`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: responsibility transfer has been requested and is waiting for explicit acceptance
- Emitted when: `RequestHandoffCommand` succeeds
- Required payload fields: `handoffId`, `encounterVersion`, `fromState`, `toState`, `targetRole`, `targetUserId`, `urgency`, `requestedAt`, `timeoutAt`, `clinicalSummary`
- Optional payload fields: `openOrderIds`, `pendingTaskIds`, `blockers`
- Actor/system source rules: human actor, currently responsible doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded handoffs require reconciliation marker
- Related entity references: `encounterId`, `patientId`, `handoffId` required; `orderId` and `taskId` optional via lists
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Task Escalation`, notification routing, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `HandoffAcknowledgmentMissing`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the receiving role did not acknowledge a pending handoff within SLA
- Emitted when: handoff timeout job or scheduler detects missed acknowledgment
- Required payload fields: `handoffId`, `timeoutAt`, `targetRole`, `escalationLevel`
- Optional payload fields: `targetUserId`, `lastReminderAt`
- Actor/system source rules: system actor
- Correlation/causation fields: requires `correlationId`; `causationEventId` should reference `HandoffPending`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `handoffId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Task Escalation`, notifications, supervisor dashboards, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + escalationLevel + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `HandoffAccepted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the receiving clinician has explicitly accepted responsibility
- Emitted when: `AcceptHandoffCommand` succeeds
- Required payload fields: `handoffId`, `encounterVersion`, `fromState`, `toState`, `acceptedAt`, `receivingRole`, `receivingUserId`
- Optional payload fields: `comment`
- Actor/system source rules: human actor, receiving doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`; may include `causationEventId` for original handoff
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `handoffId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `DischargeBlocked`

- Owning/emitting module: `Encounter Lifecycle` with `Safety Controls` decision context
- Business meaning: transition to discharge-ready or closure was blocked by one or more gates
- Emitted when: discharge safety gates or blocking task gates fail
- Required payload fields: `encounterVersion`, `attemptedFromState`, `attemptedToState`, `gateIds`, `blockingCodes`
- Optional payload fields: `overrideEligible`, `blockingTaskIds`, `blockingOrderIds`, `details`
- Actor/system source rules: usually human actor initiated; system may emit during scheduled discharge validation
- Correlation/causation fields: requires `correlationId`; command-caused when triggered from API
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required; `taskId` and `orderId` optional via lists
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, `Task Escalation`, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType + gateIds hash`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `DischargeBlockCleared`

- Owning/emitting module: `Safety Controls`
- Business meaning: a previously blocking discharge condition has been resolved
- Emitted when: all relevant discharge blockers are cleared or an approved override has neutralized them
- Required payload fields: `encounterVersion`, `clearedGateIds`, `clearedAt`
- Optional payload fields: `clearedByAction`, `overrideRequestId`
- Actor/system source rules: human actor or system handler depending on cause
- Correlation/causation fields: requires `correlationId`; typically caused by task completion, conflict resolution, or override decision
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required; `overrideRequestId` optional
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: doctor UI, encounter projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + eventType + clearedGateIds hash + encounterVersion`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterReadyForDischarge`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: encounter has satisfied readiness rules and is eligible for closure
- Emitted when: `MarkReadyForDischargeCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `readyAt`
- Optional payload fields: `dischargeChecklistVersion`, `summary`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; should not normally occur in degraded mode without approved override path
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, discharge workflow UI, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterClosed`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: encounter has completed closure and ordinary workflow changes are no longer permitted
- Emitted when: `CloseEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `closedAt`, `finalDisposition`
- Optional payload fields: `closureSummary`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; closure in degraded mode should be exceptional
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, `Order Management`, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterReopenRequested`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a closed encounter has entered exceptional reopen review
- Emitted when: `ReopenEncounterCommand` is submitted and dual approval or validation is still pending
- Required payload fields: `encounterVersion`, `targetState`, `reasonCode`, `reasonText`, `requestedAt`
- Optional payload fields: `requestedApproverIds`
- Actor/system source rules: human actor, doctor/admin/supervisor
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Safety Controls`, approval workflow UI, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `EncounterReopened`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a previously closed encounter is active again in its approved target state
- Emitted when: reopen approvals succeed and the encounter is actually reopened
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `reopenedAt`, `reasonCode`
- Optional payload fields: `supersededArtifactIds`, `overrideRequestId`
- Actor/system source rules: human actor with approved workflow
- Correlation/causation fields: requires `correlationId`; should include both `causationCommandId` and `causationEventId=EncounterReopenRequested`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `overrideRequestId` optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Order Management`, `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `TransitionBlocked`

- Owning/emitting module: module that evaluated the blocking gate, usually `Safety Controls` or `Encounter Lifecycle`
- Business meaning: a requested transition could not proceed due to state, permission, or policy violation
- Emitted when: a protected transition is rejected after policy evaluation
- Required payload fields: `attemptedTransition`, `gateIds`, `blockingCodes`
- Optional payload fields: `details`, `overrideEligible`
- Actor/system source rules: human or system depending on trigger source
- Correlation/causation fields: requires `correlationId`; command-caused when originating from API
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId` recommended
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Audit/Event Ledger`, metrics/monitoring, UI error projection
- Audit sensitivity: `MEDIUM`
- Idempotency / deduplication expectations: `encounterId + attemptedTransition + gateIds hash + correlationId`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## 4.2 Order Management Events

### `OrderCreated`

- Owning/emitting module: `Order Management`
- Business meaning: a new order has been created within an active encounter
- Emitted when: order create command succeeds
- Required payload fields: `orderVersion`, `orderType`, `orderStatus`, `createdAt`
- Optional payload fields: `priority`, `instructions`, `externalIntegrationRequired`
- Actor/system source rules: human actor, usually doctor
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded order creation must set reconciliation marker
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Safety Controls`, `Task Escalation`, `Audit/Event Ledger`, order projections
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `orderId + orderVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `CriticalOrderCreated`

- Owning/emitting module: `Order Management`
- Business meaning: a newly created order requires urgent downstream action due to criticality or emergency context
- Emitted when: order classification policy marks the order as critical
- Required payload fields: `orderVersion`, `orderType`, `criticalityReason`, `dueBy`, `encounterArchetype`
- Optional payload fields: `priorityLabel`, `escalationHint`
- Actor/system source rules: human or integration-assisted create, but business owner is `Order Management`
- Correlation/causation fields: requires `correlationId`; should include `causationEventId=OrderCreated` when emitted as derived
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Task Escalation`, notifications, `Safety Controls`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `orderId + orderVersion + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `OrderUpdated`

- Owning/emitting module: `Order Management`
- Business meaning: an existing order has changed without being cancelled
- Emitted when: order update command succeeds
- Required payload fields: `orderVersion`, `previousStatus`, `newStatus`, `updatedAt`, `changedFieldSet`
- Optional payload fields: `updateReason`, `highRiskChange`
- Actor/system source rules: human actor; some integration-originated updates are allowed for fulfillment status
- Correlation/causation fields: requires `correlationId`, `causationCommandId` or `causationEventId` for integration sync
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Safety Controls`, order projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `orderId + orderVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `OrderCancelled`

- Owning/emitting module: `Order Management`
- Business meaning: an order has been cancelled or voided through governed workflow
- Emitted when: cancellation succeeds
- Required payload fields: `orderVersion`, `cancelledAt`, `cancellationReason`
- Optional payload fields: `cancelledByRole`, `replacedByOrderId`
- Actor/system source rules: human actor except system-driven cancellation during rollback/reconciliation
- Correlation/causation fields: requires `correlationId`, `causationCommandId` or `causationEventId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: order projections, `Safety Controls`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `orderId + orderVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `LabResultReceived`

- Owning/emitting module: `Order Management`
- Business meaning: a lab result has been received for an existing lab order
- Emitted when: lab integration or manual entry records a result
- Required payload fields: `orderVersion`, `receivedAt`, `resultStatus`, `resultReference`
- Optional payload fields: `abnormalFlag`, `resultSummary`
- Actor/system source rules: `INTEGRATION` or human backfill
- Correlation/causation fields: requires `correlationId`; integration-originated events use external causation mapping when available
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Safety Controls`, doctor UI, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: external result identifier or `orderId + resultReference + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `AbnormalLabResultReceived`

- Owning/emitting module: `Order Management`
- Business meaning: a received lab result requires urgent clinical review
- Emitted when: lab result evaluation marks result abnormal/critical
- Required payload fields: `orderVersion`, `receivedAt`, `abnormalClass`, `criticalFlag`, `resultReference`
- Optional payload fields: `abnormalDetails`, `recommendedReviewWindow`
- Actor/system source rules: typically `INTEGRATION`, may be derived by system policy from `LabResultReceived`
- Correlation/causation fields: requires `correlationId`; should include `causationEventId=LabResultReceived`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor notifications, `Task Escalation`, `Safety Controls`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `orderId + resultReference + abnormalClass + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## 4.3 Safety Controls Events

### `MedicationConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: a medication-related safety conflict has been detected
- Emitted when: medication order validation fails or post-order evaluation identifies risk
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `conflictingMedicationIds`, `details`, `overrideEligible`
- Actor/system source rules: usually system-derived from order evaluation
- Correlation/causation fields: requires `correlationId`; should include `causationEventId` such as `OrderCreated` or `OrderUpdated`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, pharmacist UI, assigned nurse UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `AllergyConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: an allergy-based safety conflict has been detected
- Emitted when: medication or order validation contradicts known allergies
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `allergyCode`, `details`, `overrideEligible`
- Actor/system source rules: system-derived from evaluation
- Correlation/causation fields: requires `correlationId`; typically caused by order events
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, pharmacist UI, nurse UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `OrderConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: a non-medication/non-allergy order conflict has been detected, such as contraindication or duplicate risk
- Emitted when: order rule engine detects policy violation
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `details`, `overrideEligible`, `relatedOrderIds`
- Actor/system source rules: system-derived from order evaluation
- Correlation/causation fields: requires `correlationId`; typically caused by order events
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required; `orderId` list optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, `Order Management`, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

### `OverrideRequested`

- Owning/emitting module: `Safety Controls`
- Business meaning: a blocked or protected action has entered override/approval workflow
- Emitted when: transition or order action requires override or dual approval
- Required payload fields: `overrideRequestId`, `overrideType`, `requestedAt`, `requiredRoles`, `requestedAction`
- Optional payload fields: `reason`, `blockingCodes`, `expiresAt`
- Actor/system source rules: human actor initiates; system may create follow-on request from blocked action
- Correlation/causation fields: requires `correlationId`; command-caused or derived from blocked event
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: approval UI, notifications, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

### `OverrideGranted`

- Owning/emitting module: `Safety Controls`
- Business meaning: an override request has been approved and downstream action may proceed
- Emitted when: required override or dual approval succeeds
- Required payload fields: `overrideRequestId`, `grantedAt`, `approvalMode`
- Optional payload fields: `approverIds`, `approvalNotes`
- Actor/system source rules: human approver workflow
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=OverrideRequested`
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: original blocked workflow, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + approvalMode + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

### `OverrideDenied`

- Owning/emitting module: `Safety Controls`
- Business meaning: an override request has been rejected
- Emitted when: approver denies the request or it expires under policy
- Required payload fields: `overrideRequestId`, `deniedAt`, `denialReason`
- Optional payload fields: `approverIds`, `expiryCause`
- Actor/system source rules: human approver or system expiry job
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=OverrideRequested`
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: original requester UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

### `BreakGlassAccessUsed`

- Owning/emitting module: `Safety Controls`
- Business meaning: emergency elevated access has been used outside normal least-privilege scope
- Emitted when: break-glass session is activated
- Required payload fields: `breakGlassSessionId`, `reasonText`, `activatedAt`, `dataScope`
- Optional payload fields: `expiresAt`, `justificationCode`
- Actor/system source rules: human actor with elevated privileges
- Correlation/causation fields: requires `correlationId`, usually command-caused by access request
- Operational mode fields: required
- Related entity references: `patientId` recommended when patient-scoped; `encounterId` optional if encounter-scoped
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: compliance review queue, admin notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `breakGlassSessionId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

## 4.4 Operational Mode and Reconciliation Events

### `DegradedModeEntered`

- Owning/emitting module: `Safety Controls`
- Business meaning: system has entered degraded operational mode
- Emitted when: health rule triggers or operator/admin declares degradation
- Required payload fields: `degradedSessionId`, `enteredAt`, `triggerType`, `affectedModules`
- Optional payload fields: `triggerDetails`, `declaredBy`
- Actor/system source rules: system or human operator/admin
- Correlation/causation fields: requires `correlationId`; command-caused only for manual declaration
- Operational mode fields: `operationalMode=DEGRADED`, `reconciliationRequired=true`
- Related entity references: `degradedSessionId` required; encounter/patient/order/task refs absent unless scoped incident
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: all active clinical UIs, ops/notifications, `Audit/Event Ledger`, reconciliation planning
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `degradedSessionId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `DegradedModeCleared`

- Owning/emitting module: `Safety Controls`
- Business meaning: degraded operational status has been lifted, but reconciliation may still be pending
- Emitted when: ops and admin confirmation clear degraded mode
- Required payload fields: `degradedSessionId`, `clearedAt`, `clearedBy`
- Optional payload fields: `clearReason`, `remainingGapCount`
- Actor/system source rules: human operator/admin combination or system-assisted workflow
- Correlation/causation fields: requires `correlationId`; may reference `causationEventId=DegradedModeEntered`
- Operational mode fields: `operationalMode=NORMAL`, `reconciliationRequired` usually still true until completion
- Related entity references: `degradedSessionId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: ops dashboards, reconciliation workflow, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `degradedSessionId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `TransitionMarkedForReconciliation`

- Owning/emitting module: `Safety Controls`
- Business meaning: a workflow action was allowed during degraded mode and must be reconciled later
- Emitted when: protected transitions proceed under degraded mode
- Required payload fields: `degradedSessionId`, `transitionType`, `markedAt`
- Optional payload fields: `reconciliationHint`, `affectedFieldSet`
- Actor/system source rules: system-derived in response to a degraded transition
- Correlation/causation fields: requires `correlationId`; should include `causationEventId` for the underlying transition event
- Operational mode fields: `operationalMode=DEGRADED`, `reconciliationRequired=true`
- Related entity references: `encounterId` required; `patientId` recommended; `degradedSessionId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: reconciliation workflow, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + degradedSessionId + transitionType + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `ReconciliationRequired`

- Owning/emitting module: `Safety Controls`
- Business meaning: post-degraded reconciliation work has been formally opened
- Emitted when: degraded mode clears or a specific transition/order requires later reconciliation
- Required payload fields: `reconciliationJobId`, `degradedSessionId`, `openedAt`, `scope`
- Optional payload fields: `affectedEntityRefs`, `priority`, `ownerHints`
- Actor/system source rules: system-derived
- Correlation/causation fields: requires `correlationId`; should reference degraded-mode or reconciliation-triggering event
- Operational mode fields: `operationalMode` reflects current system state; `reconciliationRequired=true`
- Related entity references: `reconciliationJobId` required; `encounterId`, `patientId`, `orderId`, `taskId` optional by scope
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: ops/admin workflow, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `ReconciliationCompleted`

- Owning/emitting module: `Safety Controls`
- Business meaning: required reconciliation work has completed and discrepancies are resolved or recorded
- Emitted when: reconciliation job closes successfully
- Required payload fields: `reconciliationJobId`, `completedAt`, `outcome`
- Optional payload fields: `resolvedGapCount`, `remainingGapCount`, `summary`
- Actor/system source rules: human or system-assisted completion workflow
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=ReconciliationRequired`
- Operational mode fields: required; usually `NORMAL`
- Related entity references: `reconciliationJobId` required; related refs optional by scope
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: ops dashboards, `Audit/Event Ledger`, encounter/order/task projections if scoped
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `UnresolvedReconciliationGapDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: reconciliation found or retained a gap that blocks safe workflow progression
- Emitted when: reconciliation processing identifies unresolved discrepancy
- Required payload fields: `reconciliationJobId`, `gapCode`, `detectedAt`, `severity`
- Optional payload fields: `affectedEntityRefs`, `details`
- Actor/system source rules: system or reconciliation operator
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=ReconciliationRequired`
- Operational mode fields: required; `reconciliationRequired=true`
- Related entity references: `reconciliationJobId` required; encounter/order/task refs as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: ops/admin workflow, `Encounter Lifecycle`, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + gapCode + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## 4.5 Task Escalation Events

### `CriticalTaskCreated`

- Owning/emitting module: `Task Escalation`
- Business meaning: a new critical task has been created and assigned
- Emitted when: task generation policy derives a critical task from workflow or safety event
- Required payload fields: `taskVersion`, `taskType`, `priority`, `assignedRole`, `dueAt`, `createdAt`
- Optional payload fields: `assignedUserId`, `originEventType`, `notes`
- Actor/system source rules: system-derived or human-created within governed workflow
- Correlation/causation fields: requires `correlationId`; should reference triggering event such as `CriticalOrderCreated`, `HandoffPending`, or `DischargeBlocked`
- Operational mode fields: required
- Related entity references: `taskId`, `encounterId`, `patientId` required; `orderId` optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: task dashboards, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `taskId + taskVersion + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `CriticalTaskOverdue`

- Owning/emitting module: `Task Escalation`
- Business meaning: a critical task has missed its due SLA
- Emitted when: scheduler or task policy detects overdue status
- Required payload fields: `taskVersion`, `overdueAt`, `priority`, `escalationLevel`
- Optional payload fields: `assignedUserId`, `assignedRole`, `slaCode`
- Actor/system source rules: system actor
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=CriticalTaskCreated`
- Operational mode fields: required
- Related entity references: `taskId`, `encounterId`, `patientId` required; `orderId` optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: notifications, supervisor dashboards, `Safety Controls`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `taskId + escalationLevel + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `TaskEscalated`

- Owning/emitting module: `Task Escalation`
- Business meaning: responsibility or visibility for a task has been escalated beyond the current owner
- Emitted when: escalation workflow progresses to lead/supervisor/admin
- Required payload fields: `taskVersion`, `escalatedAt`, `newEscalationLevel`, `targetRole`
- Optional payload fields: `targetUserId`, `escalationReason`
- Actor/system source rules: system or supervisor action
- Correlation/causation fields: requires `correlationId`; usually references `CriticalTaskOverdue`
- Operational mode fields: required
- Related entity references: `taskId`, `encounterId`, `patientId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: supervisor dashboards, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `taskId + newEscalationLevel + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

### `TaskCompleted`

- Owning/emitting module: `Task Escalation`
- Business meaning: an open task has been completed and no longer blocks its dependent workflow
- Emitted when: task completion succeeds
- Required payload fields: `taskVersion`, `completedAt`, `completionCode`
- Optional payload fields: `completionNotes`
- Actor/system source rules: human actor or system resolver
- Correlation/causation fields: requires `correlationId`, command- or event-caused
- Operational mode fields: required
- Related entity references: `taskId`, `encounterId`, `patientId` required; `orderId` optional
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Encounter Lifecycle`, `Safety Controls`, task projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `taskId + taskVersion + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## 5. Event Family Summary

| Event Family | Immediate-Action Examples | Observational Examples |
|---|---|---|
| encounter workflow | `HandoffPending`, `DischargeBlocked`, `EncounterReopenRequested`, `EncounterReopened` | `EncounterOpened`, `EncounterCheckedIn`, `EncounterClosed` |
| order workflow | `CriticalOrderCreated`, `AbnormalLabResultReceived` | `OrderCreated`, `OrderUpdated`, `OrderCancelled`, `LabResultReceived` |
| safety | `MedicationConflictDetected`, `OverrideRequested`, `BreakGlassAccessUsed`, `DegradedModeEntered`, `ReconciliationRequired` | `DegradedModeCleared`, `ReconciliationCompleted` |
| tasks | `CriticalTaskCreated`, `CriticalTaskOverdue`, `TaskEscalated` | `TaskCompleted` |

## 6. Recommended Java Event Base Types

```java
public interface DomainEvent {
    String eventId();
    String eventType();
    int schemaVersion();
    Instant occurredAt();
    Instant emittedAt();
    String sourceModule();
    ActorSourceType actorSourceType();
    String actorId();
    String actorRole();
    String correlationId();
    String causationCommandId();
    String causationEventId();
    OperationalMode operationalMode();
    boolean reconciliationRequired();
    EntityRefs refs();
}
```

```java
public record EntityRefs(
    String encounterId,
    String patientId,
    String orderId,
    String taskId,
    String handoffId,
    String overrideRequestId,
    String degradedSessionId,
    String reconciliationJobId
) {}
```

## 7. Immediate Follow-On Artifacts

1. Java event class map per module
2. event-to-task-generation policy spec
3. event-to-notification routing matrix
4. audit/event ledger table design
5. websocket/subscription channel contract
