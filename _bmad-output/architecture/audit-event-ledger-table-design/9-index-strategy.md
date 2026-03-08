# 9. Index Strategy

## Primary Indexes on `audit.domain_event_ledger`

Create BTREE indexes for the most important query paths:

- `(event_type, occurred_at desc)`
- `(correlation_id, emitted_at asc)`
- `(causation_command_id, emitted_at asc)` where `causation_command_id is not null`
- `(causation_event_id, emitted_at asc)` where `causation_event_id is not null`
- `(encounter_id, occurred_at desc, ledger_seq desc)` where `encounter_id is not null`
- `(patient_id, occurred_at desc, ledger_seq desc)` where `patient_id is not null`
- `(order_id, occurred_at desc, ledger_seq desc)` where `order_id is not null`
- `(task_id, occurred_at desc, ledger_seq desc)` where `task_id is not null`
- `(handoff_id, occurred_at desc, ledger_seq desc)` where `handoff_id is not null`
- `(override_request_id, occurred_at desc, ledger_seq desc)` where `override_request_id is not null`
- `(degraded_session_id, occurred_at desc, ledger_seq desc)` where `degraded_session_id is not null`
- `(reconciliation_job_id, occurred_at desc, ledger_seq desc)` where `reconciliation_job_id is not null`
- `(retention_policy_code, occurred_at asc)`

Create one BRIN index for large-range time scans:

- `brin(occurred_at)`

JSONB guidance:

1. Do not create a blanket GIN index on `payload_json` in v1.
2. Add targeted GIN or expression indexes later only when a stable query pattern proves necessary.

## Projection Table Indexes

- `audit.audit_event_record`
  `(review_queue, review_status, occurred_at desc)`
  `(case_key, occurred_at asc)` where `case_key is not null`
  `(export_batch_id)` where `export_batch_id is not null`

- `audit.access_audit_entry`
  `(review_status, occurred_at desc)`
  `(patient_id, occurred_at desc)` where `patient_id is not null`
  `(actor_id, occurred_at desc)`

- `audit.reconciliation_record`
  `(status, opened_at desc)`
  `(degraded_session_id)` where `degraded_session_id is not null`
  `(owner_role, status)` where `owner_role is not null`
