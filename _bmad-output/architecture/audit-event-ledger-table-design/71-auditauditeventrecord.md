# 7.1 `audit.audit_event_record`

Purpose:

- denormalized projection for review queues, report generation, and export selection
- keeps review workflow metadata out of the immutable core ledger row

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `audit_record_id` | `bigserial` | no | primary key |
| `event_id` | `varchar(64)` | no | unique FK-style reference to ledger |
| `event_type` | `varchar(128)` | no | copied for simpler reporting |
| `occurred_at` | `timestamptz` | no | copied from ledger |
| `report_bucket` | `varchar(32)` | no | `CLINICAL`, `SECURITY`, `OPERATIONAL` |
| `review_required` | `boolean` | no | whether human review is needed |
| `review_queue` | `varchar(32)` | yes | `COMPLIANCE`, `SECURITY`, `OPS_RECONCILIATION`, etc. |
| `review_status` | `varchar(32)` | no | `NOT_REQUIRED`, `OPEN`, `IN_REVIEW`, `CLOSED` |
| `reviewer_id` | `varchar(128)` | yes | assigned reviewer |
| `reviewed_at` | `timestamptz` | yes | closure time |
| `review_outcome` | `varchar(32)` | yes | `CONFIRMED`, `FALSE_POSITIVE`, `APPROVED`, `ESCALATED` |
| `case_key` | `varchar(128)` | yes | groups related records under one review case |
| `summary_json` | `jsonb` | yes | denormalized report summary |
| `legal_hold` | `boolean` | no | copied or overridden from ledger policy |
| `export_batch_id` | `bigint` | yes | latest export batch if exported |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | managed by projection updater |

Rules:

1. `audit_event_record` is mutable because it is a review projection, not the immutable ledger itself.
2. One `audit_event_record` should usually exist per domain event, but only high-value events need review metadata populated.
