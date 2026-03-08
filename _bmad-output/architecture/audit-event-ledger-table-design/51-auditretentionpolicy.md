# 5.1 `audit.retention_policy`

Purpose:

- defines retention behavior by retention significance
- centralizes legal-hold and export-signature rules

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `policy_code` | `varchar(64)` | no | primary key; example `CLINICAL_AUDIT_7Y_PLUS` |
| `minimum_retention_days` | `integer` | no | `2555` for 7 years plus leap allowance, `366` for 1 year |
| `hard_delete_allowed` | `boolean` | no | false for clinical, security, and operational safety policies |
| `signed_export_required` | `boolean` | no | true for all audit-significant policies |
| `legal_hold_supported` | `boolean` | no | true for all policies |
| `description` | `text` | no | policy description |
| `created_at` | `timestamptz` | no | default `now()` |

Seed rows:

- `CLINICAL_AUDIT_7Y_PLUS`
- `SECURITY_AUDIT_7Y_PLUS`
- `OPERATIONAL_SAFETY_7Y_PLUS`
- `STANDARD_OPERATIONAL_1Y`
