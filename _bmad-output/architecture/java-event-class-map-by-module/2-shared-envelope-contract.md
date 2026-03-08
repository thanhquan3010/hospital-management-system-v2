# 2. Shared Envelope Contract

## Required on Every Event Class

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

## Conditionally Required but Always Modeled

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
