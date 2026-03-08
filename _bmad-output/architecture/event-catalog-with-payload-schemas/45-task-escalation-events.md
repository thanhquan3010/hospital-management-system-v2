# 4.5 Task Escalation Events

## `CriticalTaskCreated`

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

## `CriticalTaskOverdue`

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

## `TaskEscalated`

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

## `TaskCompleted`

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
