# 5.3 Order Management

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
