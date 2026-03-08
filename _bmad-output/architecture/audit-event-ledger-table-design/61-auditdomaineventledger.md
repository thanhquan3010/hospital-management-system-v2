# 6.1 `audit.domain_event_ledger`

Purpose:

- authoritative append-only record of all approved domain events
- primary source for encounter timelines, patient audit history, reconciliation evidence, and compliance exports

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `ledger_seq` | `bigserial` | no | surrogate primary key for stable ordering |
| `event_id` | `varchar(64)` | no | globally unique event identifier |
| `event_type` | `varchar(128)` | no | FK-style validated against registry |
| `schema_version` | `integer` | no | from event envelope |
| `occurred_at` | `timestamptz` | no | business event time |
| `emitted_at` | `timestamptz` | no | publication time |
| `appended_at` | `timestamptz` | no | append time inside the ledger |
| `source_module` | `varchar(32)` | no | `patient`, `encounter`, `order`, `task`, `safety`, `audit` |
| `event_family` | `varchar(32)` | no | denormalized from registry |
| `action_class` | `varchar(32)` | no | denormalized from registry |
| `audit_sensitivity` | `varchar(32)` | no | denormalized from registry |
| `retention_policy_code` | `varchar(64)` | no | FK to retention policy |
| `actor_source_type` | `varchar(16)` | no | `HUMAN`, `SYSTEM`, `INTEGRATION` |
| `actor_id` | `varchar(128)` | no | actor identifier or system token |
| `actor_role` | `varchar(64)` | no | role at emission time |
| `department_id` | `varchar(64)` | yes | nullable by event type |
| `correlation_id` | `varchar(128)` | no | trace across command/event chain |
| `causation_command_id` | `varchar(128)` | yes | nullable for non-command-derived events |
| `causation_event_id` | `varchar(64)` | yes | nullable for root events |
| `operational_mode` | `varchar(16)` | no | `NORMAL` or `DEGRADED` |
| `reconciliation_required` | `boolean` | no | from envelope |
| `encounter_id` | `varchar(64)` | yes | denormalized from refs |
| `patient_id` | `varchar(64)` | yes | denormalized from refs |
| `order_id` | `varchar(64)` | yes | denormalized from refs |
| `task_id` | `varchar(64)` | yes | denormalized from refs |
| `handoff_id` | `varchar(64)` | yes | denormalized from refs |
| `override_request_id` | `varchar(64)` | yes | denormalized from refs |
| `degraded_session_id` | `varchar(64)` | yes | denormalized from refs |
| `reconciliation_job_id` | `varchar(64)` | yes | denormalized from refs |
| `natural_dedupe_key` | `text` | yes | canonical business dedupe key string |
| `natural_dedupe_key_hash` | `char(64)` | yes | SHA-256 or equivalent of dedupe key |
| `refs_json` | `jsonb` | no | exact refs object from the event envelope |
| `payload_json` | `jsonb` | no | exact payload object |
| `event_json` | `jsonb` | no | full canonical event envelope |
| `content_hash` | `char(64)` | no | content hash of canonical event JSON |
| `previous_content_hash` | `char(64)` | yes | previous ledger row hash for tamper evidence |
| `legal_hold` | `boolean` | no | default false |
| `append_source` | `varchar(32)` | no | `APPLICATION_EVENT`, `BACKFILL`, `RECONCILIATION_IMPORT` |

Recommended keys and constraints:

- primary key: `ledger_seq`
- unique: `event_id`
- unique partial: `natural_dedupe_key_hash` where not null
- check: `appended_at >= emitted_at`
- check: `occurred_at <= emitted_at + interval '5 minutes'` only if operationally acceptable; otherwise enforce in application layer, not DB
- check: `jsonb_typeof(refs_json) = 'object'`
- check: `jsonb_typeof(payload_json) = 'object'`

Design notes:

1. Keep scalar ref columns even though they duplicate `refs_json`; they are needed for query performance and index clarity.
2. Keep `event_json` for forensic fidelity and export simplicity.
3. Do not declare a physical foreign key from `causation_event_id` back to `event_id`; it adds write-path fragility and complicates backfills.
4. Use `previous_content_hash` plus signed export manifests to provide tamper-evident history.
