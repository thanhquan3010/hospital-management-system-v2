# 7.4 `audit.audit_export_batch`

Purpose:

- tracks signed or otherwise tamper-evident audit exports
- satisfies the requirement that audit exports be signed or tamper-evident

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `export_batch_id` | `bigserial` | no | primary key |
| `export_type` | `varchar(32)` | no | `CLINICAL_AUDIT`, `SECURITY_REVIEW`, `RECONCILIATION_REVIEW` |
| `from_occurred_at` | `timestamptz` | no | inclusive range |
| `to_occurred_at` | `timestamptz` | no | inclusive range |
| `record_count` | `integer` | no | exported row count |
| `manifest_hash` | `char(64)` | no | hash of ordered exported record set |
| `signature_ref` | `text` | yes | detached signature or key reference |
| `exported_by` | `varchar(128)` | no | actor or system job |
| `exported_at` | `timestamptz` | no | default `now()` |
| `storage_ref` | `text` | yes | portable object storage or file reference |
| `notes` | `text` | yes | optional notes |
