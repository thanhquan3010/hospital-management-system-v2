# 5.5 Safety Controls

Emitting module: `Safety Controls`
Suggested `sourceModule`: `safety`

- `DischargeBlockClearedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, correlation required
  Payload: `encounterVersion`, `clearedGateIds`, `clearedAt`
  Consumers: doctor UI, encounter projections, `Audit/Event Ledger`
  Ref note: `refs.overrideRequestId` is optional.

- `MedicationConflictDetectedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationEventId` recommended
  Payload: `conflictId`, `conflictCode`, `severity`, `detectedAt`
  Consumers: doctor UI, pharmacist UI, assigned nurse UI, notifications, `Audit/Event Ledger`

- `AllergyConflictDetectedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationEventId` recommended
  Payload: `conflictId`, `conflictCode`, `severity`, `detectedAt`
  Consumers: doctor UI, pharmacist UI, nurse UI, notifications, `Audit/Event Ledger`

- `OrderConflictDetectedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationEventId` recommended
  Payload: `conflictId`, `conflictCode`, `severity`, `detectedAt`
  Consumers: doctor UI, `Order Management`, notifications, `Audit/Event Ledger`
  Ref note: list-style related order refs may also appear inside payload when needed.

- `OverrideRequestedEvent extends AbstractOverrideWorkflowEvent`
  Envelope: `refs.encounterId`, `refs.overrideRequestId`, correlation required
  Payload: `overrideRequestId`, `overrideType`, `requestedAt`, `requiredRoles`, `requestedAction`
  Consumers: approval UI, notifications, `Task Escalation`, `Audit/Event Ledger`
  Ref note: `refs.patientId`, `refs.orderId`, and `refs.taskId` are present when the blocked action was patient-, order-, or task-scoped.

- `OverrideGrantedEvent extends AbstractOverrideWorkflowEvent`
  Envelope: `refs.encounterId`, `refs.overrideRequestId`, correlation required, `causationEventId` recommended
  Payload: `overrideRequestId`, `grantedAt`, `approvalMode`
  Consumers: original blocked workflow, notifications, `Audit/Event Ledger`

- `OverrideDeniedEvent extends AbstractOverrideWorkflowEvent`
  Envelope: `refs.encounterId`, `refs.overrideRequestId`, correlation required, `causationEventId` recommended
  Payload: `overrideRequestId`, `deniedAt`, `denialReason`
  Consumers: original requester UI, notifications, `Audit/Event Ledger`

- `BreakGlassAccessUsedEvent extends AbstractDomainEvent`
  Envelope: correlation required, patient and encounter refs only when available in scope
  Payload: `breakGlassSessionId`, `reasonText`, `activatedAt`, `dataScope`
  Consumers: compliance review queue, admin notifications, `Audit/Event Ledger`
  Design note: keep this on `AbstractDomainEvent` because the event may be patient-scoped, encounter-scoped, both, or neither.

- `DegradedModeEnteredEvent extends AbstractDegradedModeEvent`
  Envelope: `refs.degradedSessionId`, `operationalMode=DEGRADED`, `reconciliationRequired=true`, correlation required
  Payload: `degradedSessionId`, `enteredAt`, `triggerType`, `affectedModules`
  Consumers: all active clinical UIs, ops/notifications, `Audit/Event Ledger`, reconciliation planning

- `DegradedModeClearedEvent extends AbstractDegradedModeEvent`
  Envelope: `refs.degradedSessionId`, correlation required, optional `causationEventId`
  Payload: `degradedSessionId`, `clearedAt`, `clearedBy`
  Consumers: ops dashboards, reconciliation workflow, `Audit/Event Ledger`

- `TransitionMarkedForReconciliationEvent extends AbstractDegradedModeEvent`
  Envelope: `refs.degradedSessionId`, `refs.encounterId`, correlation required, `causationEventId` recommended, `operationalMode=DEGRADED`, `reconciliationRequired=true`
  Payload: `degradedSessionId`, `transitionType`, `markedAt`
  Consumers: reconciliation workflow, `Audit/Event Ledger`

- `ReconciliationRequiredEvent extends AbstractReconciliationEvent`
  Envelope: `refs.reconciliationJobId`, correlation required, `reconciliationRequired=true`
  Payload: `reconciliationJobId`, `degradedSessionId`, `openedAt`, `scope`
  Consumers: ops/admin workflow, `Task Escalation`, `Audit/Event Ledger`
  Ref note: `refs.encounterId`, `refs.patientId`, `refs.orderId`, and `refs.taskId` are optional by scope.

- `ReconciliationCompletedEvent extends AbstractReconciliationEvent`
  Envelope: `refs.reconciliationJobId`, correlation required, `causationEventId` recommended
  Payload: `reconciliationJobId`, `completedAt`, `outcome`
  Consumers: ops dashboards, `Audit/Event Ledger`, encounter/order/task projections if scoped

- `UnresolvedReconciliationGapDetectedEvent extends AbstractReconciliationEvent`
  Envelope: `refs.reconciliationJobId`, correlation required, `causationEventId` recommended, `reconciliationRequired=true`
  Payload: `reconciliationJobId`, `gapCode`, `detectedAt`, `severity`
  Consumers: ops/admin workflow, `Encounter Lifecycle`, `Task Escalation`, `Audit/Event Ledger`

- `TransitionBlockedEvent extends AbstractEncounterScopedEvent`
  Envelope: `refs.encounterId`, correlation required, `patientId` recommended, command causation when API-triggered
  Payload: `attemptedTransition`, `gateIds`, `blockingCodes`
  Consumers: `Audit/Event Ledger`, metrics/monitoring, UI error projection
  Ownership note: use the same shared concrete class as the encounter section; do not create a second type.
