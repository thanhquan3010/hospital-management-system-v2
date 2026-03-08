# 4.2 Order Management Events

## `OrderCreated`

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

## `CriticalOrderCreated`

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

## `OrderUpdated`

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

## `OrderCancelled`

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

## `LabResultReceived`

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

## `AbnormalLabResultReceived`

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
