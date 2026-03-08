# Java Event Class Map by Module

## Purpose

This artifact maps the current v1 event catalog into Java event classes for a Spring-based modular monolith.

It is aligned to:

- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)
- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [encounter-command-service-api-contract.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-command-service-api-contract.md)
- [event-catalog-with-payload-schemas.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-catalog-with-payload-schemas.md)

It is intended to feed:

- Spring application event classes
- `ApplicationEventPublisher` usage from module application services
- `@TransactionalEventListener` handler design
- package and dependency boundaries inside the modular monolith

## 1. Spring Event Design Stance

1. Publish plain immutable Java event objects through Spring `ApplicationEventPublisher`; do not extend Spring `ApplicationEvent`.
2. Keep the full event envelope on a shared base type so every published event is audit-ready at emission time.
3. Put concrete published event classes in the emitting module package, not in a generic shared dump package.
4. Keep abstract base event types in a small shared kernel because several modules share the same reference patterns.
5. Use `@TransactionalEventListener(phase = AFTER_COMMIT)` for cross-module reactions so downstream modules only react to committed state.
6. Keep the serialized `eventType` exactly aligned to the catalog names such as `EncounterOpened` and `TaskEscalated`.

## 2. Shared Envelope Contract

### Required on Every Event Class

Every concrete event class inherits these required envelope fields from `AbstractDomainEvent`:

- `eventId`
- `eventType`
- `schemaVersion`
- `occurredAt`
- `emittedAt`
- `sourceModule`
- `actorSourceType`
- `actorId`
- `actorRole`
- `correlationId`
- `operationalMode`
- `reconciliationRequired`
- `refs`

### Conditionally Required but Always Modeled

These fields should live on the shared base type and be validated by each concrete subclass as needed:

- `departmentId`
- `causationCommandId`
- `causationEventId`
- `refs.encounterId`
- `refs.patientId`
- `refs.orderId`
- `refs.taskId`
- `refs.handoffId`
- `refs.overrideRequestId`
- `refs.degradedSessionId`
- `refs.reconciliationJobId`

## 3. Recommended Base Type Hierarchy

```text
DomainEvent
`-- AbstractDomainEvent
    |-- AbstractEncounterScopedEvent
    |   |-- AbstractPatientEncounterEvent
    |   |   |-- AbstractHandoffEvent
    |   |   |-- AbstractOrderEvent
    |   |   `-- AbstractTaskEvent
    |   `-- AbstractOverrideWorkflowEvent
    |-- AbstractDegradedModeEvent
    `-- AbstractReconciliationEvent
```

### Base Type Responsibilities

- `DomainEvent`
  Defines the stable envelope contract from the event catalog.

- `AbstractDomainEvent`
  Owns every common envelope field and baseline validation such as non-null `eventId`, `eventType`, `occurredAt`, and `correlationId`.

- `AbstractEncounterScopedEvent`
  Adds validation that `refs.encounterId` is present. Use for encounter-centered events where `patientId` may be optional or only recommended.

- `AbstractPatientEncounterEvent`
  Adds validation that `refs.patientId` is present in addition to `refs.encounterId`. This is the default base for clinically meaningful encounter events.

- `AbstractHandoffEvent`
  Adds validation that `refs.handoffId` is present.

- `AbstractOrderEvent`
  Adds validation that `refs.orderId` is present.

- `AbstractTaskEvent`
  Adds validation that `refs.taskId` is present.

- `AbstractOverrideWorkflowEvent`
  Adds validation that `refs.overrideRequestId` is present. Use only for explicit override lifecycle events.

- `AbstractDegradedModeEvent`
  Adds validation that `refs.degradedSessionId` is present.

- `AbstractReconciliationEvent`
  Adds validation that `refs.reconciliationJobId` is present.

### Shared Java Skeleton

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
    String departmentId();
    String correlationId();
    String causationCommandId();
    String causationEventId();
    OperationalMode operationalMode();
    boolean reconciliationRequired();
    EntityRefs refs();
}
```

## 4. Source Module Values

Use short stable `sourceModule` values in the envelope:

- `patient`
- `encounter`
- `order`
- `task`
- `safety`
- `audit`

## 5. Module-by-Module Event Class Map

## 5.1 Patient Identity

Emitting module: `Patient Identity`
Suggested `sourceModule`: `patient`

- No public v1 Spring application events are defined in the current baseline event catalog.
  Package: `<root>.modules.patientidentity.events.api`
  Consumer note: other modules depend on `patientId` in event refs, but this module does not yet publish its own domain events in the approved v1 catalog.
  Design rule: reserve the package now, but do not invent `PatientRegisteredEvent`-style classes until a patient identity event catalog exists.

## 5.2 Encounter Lifecycle

Emitting module: `Encounter Lifecycle`
Suggested `sourceModule`: `encounter`

- `EncounterOpenedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `archetype`, `toState`, `openedAt`
  Consumers: `Order Management`, `Audit/Event Ledger`, encounter read models

- `EncounterCheckedInEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `checkedInAt`
  Consumers: encounter projections, `Audit/Event Ledger`, queue dashboards

- `EncounterAssessmentStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `assessmentStartedAt`
  Consumers: encounter read models, `Audit/Event Ledger`

- `EncounterConsultationStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `consultationStartedAt`
  Consumers: `Order Management`, encounter read models, `Audit/Event Ledger`

- `EncounterOrdersActivatedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `activatedAt`, `initialOrderScope`
  Consumers: `Order Management`, encounter projections, `Audit/Event Ledger`

- `EncounterTreatmentStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `treatmentStartedAt`
  Consumers: `Task Escalation`, encounter read models, `Audit/Event Ledger`

- `HandoffPendingEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, `causationCommandId`
  Payload: `handoffId`, `encounterVersion`, `fromState`, `toState`, `targetRole`, `targetUserId`, `urgency`, `requestedAt`, `timeoutAt`, `clinicalSummary`
  Consumers: `Task Escalation`, notification routing, encounter read models, `Audit/Event Ledger`

- `HandoffAcknowledgmentMissingEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, correlation required, `causationEventId` recommended
  Payload: `handoffId`, `timeoutAt`, `targetRole`, `escalationLevel`
  Consumers: `Task Escalation`, notifications, supervisor dashboards, `Audit/Event Ledger`

- `HandoffAcceptedEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, `causationCommandId`, optional `causationEventId`
  Payload: `handoffId`, `encounterVersion`, `fromState`, `toState`, `acceptedAt`, `receivingRole`, `receivingUserId`
  Consumers: `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`

- `DischargeBlockedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, correlation required, command causation when API-triggered
  Payload: `encounterVersion`, `attemptedFromState`, `attemptedToState`, `gateIds`, `blockingCodes`
  Consumers: doctor UI, `Task Escalation`, notifications, `Audit/Event Ledger`
  Ownership note: emitted by `Encounter Lifecycle` with `Safety Controls` decision context.

- `EncounterReadyForDischargeEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `readyAt`
  Consumers: encounter read models, discharge workflow UI, `Audit/Event Ledger`

- `EncounterClosedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `closedAt`, `finalDisposition`
  Consumers: encounter read models, `Order Management`, `Task Escalation`, `Audit/Event Ledger`

- `EncounterReopenRequestedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `targetState`, `reasonCode`, `reasonText`, `requestedAt`
  Consumers: `Safety Controls`, approval workflow UI, `Audit/Event Ledger`

- `EncounterReopenedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, correlation required, typically `causationCommandId` and `causationEventId`
  Payload: `encounterVersion`, `fromState`, `toState`, `reopenedAt`, `reasonCode`
  Consumers: `Order Management`, `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
  Ref note: `refs.overrideRequestId` is optional when reopen flowed through override approval.

- `TransitionBlockedEvent extends AbstractEncounterScopedEvent`
  Envelope: `refs.encounterId`, correlation required, `patientId` recommended, command causation when API-triggered
  Payload: `attemptedTransition`, `gateIds`, `blockingCodes`
  Consumers: `Audit/Event Ledger`, metrics/monitoring, UI error projection
  Ownership note: this is a shared blocking event and may be emitted by either `Encounter Lifecycle` or `Safety Controls`.

## 5.3 Order Management

Emitting module: `Order Management`
Suggested `sourceModule`: `order`

- `OrderCreatedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, `causationCommandId`
  Payload: `orderVersion`, `orderType`, `orderStatus`, `createdAt`
  Consumers: `Safety Controls`, `Task Escalation`, `Audit/Event Ledger`, order projections

- `CriticalOrderCreatedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationEventId` when derived from `OrderCreated`
  Payload: `orderVersion`, `orderType`, `criticalityReason`, `dueBy`, `encounterArchetype`
  Consumers: `Task Escalation`, notifications, `Safety Controls`, `Audit/Event Ledger`

- `OrderUpdatedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationCommandId` or `causationEventId`
  Payload: `orderVersion`, `previousStatus`, `newStatus`, `updatedAt`, `changedFieldSet`
  Consumers: `Safety Controls`, order projections, `Audit/Event Ledger`

- `OrderCancelledEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationCommandId` or `causationEventId`
  Payload: `orderVersion`, `cancelledAt`, `cancellationReason`
  Consumers: order projections, `Safety Controls`, `Audit/Event Ledger`

- `LabResultReceivedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required
  Payload: `orderVersion`, `receivedAt`, `resultStatus`, `resultReference`
  Consumers: `Safety Controls`, doctor UI, `Audit/Event Ledger`
  Actor note: typically `INTEGRATION`.

- `AbnormalLabResultReceivedEvent extends AbstractOrderEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.orderId`, correlation required, `causationEventId` recommended
  Payload: `orderVersion`, `receivedAt`, `abnormalClass`, `criticalFlag`, `resultReference`
  Consumers: doctor notifications, `Task Escalation`, `Safety Controls`, `Audit/Event Ledger`

## 5.4 Task Escalation

Emitting module: `Task Escalation`
Suggested `sourceModule`: `task`

- `CriticalTaskCreatedEvent extends AbstractTaskEvent`
  Envelope: `refs.taskId`, `refs.encounterId`, `refs.patientId`, correlation required, usually `causationEventId`
  Payload: `taskVersion`, `taskType`, `priority`, `assignedRole`, `dueAt`, `createdAt`
  Consumers: task dashboards, notifications, `Audit/Event Ledger`
  Ref note: `refs.orderId` is optional when task creation came from an order event.

- `CriticalTaskOverdueEvent extends AbstractTaskEvent`
  Envelope: `refs.taskId`, `refs.encounterId`, `refs.patientId`, correlation required, `causationEventId` recommended
  Payload: `taskVersion`, `overdueAt`, `priority`, `escalationLevel`
  Consumers: notifications, supervisor dashboards, `Safety Controls`, `Audit/Event Ledger`
  Ref note: `refs.orderId` is optional.

- `TaskEscalatedEvent extends AbstractTaskEvent`
  Envelope: `refs.taskId`, `refs.encounterId`, `refs.patientId`, correlation required, usually `causationEventId`
  Payload: `taskVersion`, `escalatedAt`, `newEscalationLevel`, `targetRole`
  Consumers: supervisor dashboards, notifications, `Audit/Event Ledger`

- `TaskCompletedEvent extends AbstractTaskEvent`
  Envelope: `refs.taskId`, `refs.encounterId`, `refs.patientId`, correlation required, command or event causation
  Payload: `taskVersion`, `completedAt`, `completionCode`
  Consumers: `Encounter Lifecycle`, `Safety Controls`, task projections, `Audit/Event Ledger`
  Ref note: `refs.orderId` is optional.

## 5.5 Safety Controls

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

## 5.6 Audit / Event Ledger

Emitting module: `Audit / Event Ledger`
Suggested `sourceModule`: `audit`

- No public v1 Spring application events are defined in the current baseline event catalog.
  Package: `<root>.modules.audit.ledger.events.api`
  Consumer note: this module is the sink for every `DomainEvent` and should persist `DomainEventRecord` and related audit projections from listeners.
  Design rule: do not add secondary ledger-emitted events such as `DomainEventAppendedEvent` in v1 unless a concrete downstream use case appears. That would create a duplicate event stream with little architectural value.

## 6. Recommended Package Structure

Replace `<root>` with the actual Java base package when the backend module exists.

- `<root>.shared.events.api`
  `DomainEvent`, `AbstractDomainEvent`, `EntityRefs`, `ActorSourceType`, `OperationalMode`, `SourceModule`

- `<root>.shared.events.api.base`
  `AbstractEncounterScopedEvent`, `AbstractPatientEncounterEvent`, `AbstractHandoffEvent`, `AbstractOrderEvent`, `AbstractTaskEvent`, `AbstractOverrideWorkflowEvent`, `AbstractDegradedModeEvent`, `AbstractReconciliationEvent`

- `<root>.shared.events.api.blocking`
  `TransitionBlockedEvent`

- `<root>.modules.patientidentity.events.api`
  Reserved for future patient identity event classes

- `<root>.modules.encounter.events.api`
  `EncounterOpenedEvent`, `EncounterCheckedInEvent`, `EncounterAssessmentStartedEvent`, `EncounterConsultationStartedEvent`, `EncounterOrdersActivatedEvent`, `EncounterTreatmentStartedEvent`, `HandoffPendingEvent`, `HandoffAcknowledgmentMissingEvent`, `HandoffAcceptedEvent`, `DischargeBlockedEvent`, `EncounterReadyForDischargeEvent`, `EncounterClosedEvent`, `EncounterReopenRequestedEvent`, `EncounterReopenedEvent`

- `<root>.modules.order.events.api`
  `OrderCreatedEvent`, `CriticalOrderCreatedEvent`, `OrderUpdatedEvent`, `OrderCancelledEvent`, `LabResultReceivedEvent`, `AbnormalLabResultReceivedEvent`

- `<root>.modules.task.events.api`
  `CriticalTaskCreatedEvent`, `CriticalTaskOverdueEvent`, `TaskEscalatedEvent`, `TaskCompletedEvent`

- `<root>.modules.safety.events.api`
  `DischargeBlockClearedEvent`, `MedicationConflictDetectedEvent`, `AllergyConflictDetectedEvent`, `OrderConflictDetectedEvent`, `OverrideRequestedEvent`, `OverrideGrantedEvent`, `OverrideDeniedEvent`, `BreakGlassAccessUsedEvent`, `DegradedModeEnteredEvent`, `DegradedModeClearedEvent`, `TransitionMarkedForReconciliationEvent`, `ReconciliationRequiredEvent`, `ReconciliationCompletedEvent`, `UnresolvedReconciliationGapDetectedEvent`

- `<root>.modules.<module>.events.internal`
  Module-local publishers, event factories, and event mappers. No cross-module imports should target this package.

- `<root>.modules.<module>.events.handlers`
  `@TransactionalEventListener` consumers local to a module.

- `<root>.modules.audit.ledger.listeners`
  Append listeners and audit projectors that consume every `DomainEvent`.

## 7. Implementation Notes

1. Keep `eventType` as a constant returned by each concrete class, not an enum-derived display name.
2. Prefer constructor or factory validation that fails fast when required refs for a base type are missing.
3. Let the application layer stamp envelope metadata such as `correlationId`, `causationCommandId`, `operationalMode`, and `reconciliationRequired`.
4. Keep payload fields on the concrete class even when they duplicate IDs already present in `refs`; the catalog already requires that duplication in several cases such as `handoffId`, `overrideRequestId`, `degradedSessionId`, and `reconciliationJobId`.
5. Treat `TransitionBlockedEvent` as the single cross-module blocking type shared by encounter and safety publishers.
6. Keep `Patient Identity` and `Audit / Event Ledger` event packages intentionally sparse in v1 to stay aligned with the approved catalog instead of speculating beyond the baseline.
