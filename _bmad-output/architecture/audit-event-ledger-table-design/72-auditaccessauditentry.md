# 7.2 `audit.access_audit_entry`

Purpose:

- dedicated access and break-glass review table
- supports compliance review without scanning every event payload

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `access_audit_id` | `bigserial` | no | primary key |
| `event_id` | `varchar(64)` | no | unique reference to `BreakGlassAccessUsed` or future access events |
| `occurred_at` | `timestamptz` | no | copied from ledger |
| `actor_id` | `varchar(128)` | no | copied from ledger |
| `actor_role` | `varchar(64)` | no | copied from ledger |
| `patient_id` | `varchar(64)` | yes | nullable when not patient-scoped |
| `encounter_id` | `varchar(64)` | yes | nullable when not encounter-scoped |
| `access_type` | `varchar(32)` | no | `BREAK_GLASS`, future-proof for more access types |
| `reason_text` | `text` | yes | from payload |
| `data_scope_json` | `jsonb` | yes | copied from payload |
| `review_status` | `varchar(32)` | no | `OPEN`, `IN_REVIEW`, `CLOSED` |
| `reviewer_id` | `varchar(128)` | yes | compliance reviewer |
| `reviewed_at` | `timestamptz` | yes | review completion |
| `review_outcome` | `varchar(32)` | yes | `JUSTIFIED`, `UNJUSTIFIED`, `ESCALATED` |
| `notes` | `text` | yes | review notes |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | managed by review workflow |
