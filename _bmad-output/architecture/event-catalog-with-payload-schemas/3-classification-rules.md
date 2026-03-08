# 3. Classification Rules

## Action Class

- `IMMEDIATE_ACTION`: downstream consumers should act within workflow or safety SLA.
- `OBSERVATIONAL`: downstream consumers may process asynchronously without immediate user interruption.

## Audit Sensitivity

- `HIGH`: legally/clinically sensitive; must be retained with strong integrity guarantees.
- `MEDIUM`: operationally important; still retained and reviewable.

## Retention Significance

- `CLINICAL_AUDIT_7Y_PLUS`: retain with clinical/legal history.
- `SECURITY_AUDIT_7Y_PLUS`: retain with security/compliance history.
- `OPERATIONAL_SAFETY_7Y_PLUS`: retain due to patient-safety implications.
- `STANDARD_OPERATIONAL_1Y`: used only for lower-risk events.

## Idempotency and Deduplication Baseline

- Producers must guarantee each event instance has a unique `eventId`.
- Consumers must dedupe primarily by `eventId`.
- Producers should also use a natural dedupe key:
  - encounter events: `encounterId + encounterVersion + eventType`
  - order events: `orderId + orderVersion + eventType`
  - task events: `taskId + taskVersion + eventType`
  - handoff events: `handoffId + eventType`
  - override events: `overrideRequestId + decisionVersion + eventType`
  - degraded/reconciliation events: `degradedSessionId` or `reconciliationJobId` + `eventType`
