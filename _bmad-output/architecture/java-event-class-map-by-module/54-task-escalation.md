# 5.4 Task Escalation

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
