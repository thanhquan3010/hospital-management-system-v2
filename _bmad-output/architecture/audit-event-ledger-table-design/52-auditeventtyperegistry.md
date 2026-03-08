# 5.2 `audit.event_type_registry`

Purpose:

- maps cataloged `eventType` values to stable metadata
- lets append logic validate event names and classify rows consistently
- avoids hard-coding reporting metadata in many query paths

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `event_type` | `varchar(128)` | no | primary key; exact event catalog value |
| `owning_module` | `varchar(32)` | no | `encounter`, `order`, `task`, `safety` |
| `event_family` | `varchar(32)` | no | encounter, order, safety, task |
| `action_class` | `varchar(32)` | no | `IMMEDIATE_ACTION` or `OBSERVATIONAL` |
| `audit_sensitivity` | `varchar(32)` | no | `HIGH` or `MEDIUM` |
| `retention_policy_code` | `varchar(64)` | no | FK to `audit.retention_policy(policy_code)` |
| `schema_version_current` | `integer` | no | current supported schema version |
| `active` | `boolean` | no | default true |
| `created_at` | `timestamptz` | no | default `now()` |

Rules:

1. The append service should reject unknown or inactive `event_type` values.
2. Historical rows in the ledger must keep their stored classification even if registry metadata changes later.
