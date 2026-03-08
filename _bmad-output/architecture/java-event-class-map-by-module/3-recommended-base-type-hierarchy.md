# 3. Recommended Base Type Hierarchy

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

## Base Type Responsibilities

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

## Shared Java Skeleton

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
