# 2. Shared Field Rules

## Required on All Events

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

## Required on Some Events

- `departmentId`
- `causationCommandId`
- `causationEventId`
- all entity refs inside `refs`

## Actor Source Types

```java
public enum ActorSourceType {
    HUMAN,
    SYSTEM,
    INTEGRATION
}
```

## Correlation / Causation Rules

- `correlationId` is required on every event and flows from the user/API request or system job.
- `causationCommandId` is required for command-originated events.
- `causationEventId` is required for derived events emitted in reaction to another event.
- A derived event may contain both `causationCommandId` and `causationEventId` when traceability to both the initiating command and triggering event is useful.

## Operational Mode Rules

- `operationalMode` is always required.
- If `operationalMode=DEGRADED`, the event should also set `reconciliationRequired=true` whenever later audit/reconciliation work is expected.

## Related Entity Reference Rules

- `encounterId` is required for all encounter-centered workflow events.
- `patientId` is required for all clinically meaningful events except purely system-level events with no patient scope.
- `orderId` is required for order and order-derived safety events.
- `taskId` is required for task lifecycle events.
- `handoffId` is required for handoff lifecycle events.
- `overrideRequestId` is required for override lifecycle events.
- `degradedSessionId` is required for degraded-mode lifecycle events.
- `reconciliationJobId` is required for reconciliation lifecycle events.
