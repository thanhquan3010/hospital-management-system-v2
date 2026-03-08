# 7.3 `audit.reconciliation_record`

Purpose:

- tracks the lifecycle and evidence summary of reconciliation jobs opened by `ReconciliationRequired`
- gives operations and audit a stable projection for reconciliation review

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `reconciliation_job_id` | `varchar(64)` | no | primary key; from event refs |
| `opened_event_id` | `varchar(64)` | no | the `ReconciliationRequired` event |
| `degraded_session_id` | `varchar(64)` | yes | nullable for non-degraded reconciliation cases |
| `opened_at` | `timestamptz` | no | copied from event payload |
| `status` | `varchar(32)` | no | `OPEN`, `IN_PROGRESS`, `COMPLETED`, `BLOCKED` |
| `owner_role` | `varchar(64)` | yes | operational owner |
| `owner_user_id` | `varchar(128)` | yes | direct assignee if any |
| `scope_json` | `jsonb` | no | copied from payload |
| `related_refs_json` | `jsonb` | yes | encounter/order/task refs when present |
| `last_gap_code` | `varchar(64)` | yes | most recent unresolved gap |
| `last_gap_detected_at` | `timestamptz` | yes | gap detection time |
| `unresolved_gap_count` | `integer` | no | default 0 |
| `completed_event_id` | `varchar(64)` | yes | `ReconciliationCompleted` event |
| `completed_at` | `timestamptz` | yes | copied from completion event |
| `outcome` | `varchar(32)` | yes | from `ReconciliationCompleted` payload |
| `summary_json` | `jsonb` | yes | evidence summary |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | projection update time |
