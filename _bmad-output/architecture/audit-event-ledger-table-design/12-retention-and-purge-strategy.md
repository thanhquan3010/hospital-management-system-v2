# 12. Retention and Purge Strategy

## Required Retention Rules

- `CLINICAL_AUDIT_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `SECURITY_AUDIT_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `OPERATIONAL_SAFETY_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `STANDARD_OPERATIONAL_1Y`
  purge is allowed only after minimum retention, export if required, and no legal hold

## Purge / Archive Job Rules

1. Purge jobs operate only on retention-policy-approved records.
2. Purge jobs must skip any row with `legal_hold=true`.
3. Purge jobs must write an export manifest before deletion when `signed_export_required=true`.
4. Projection tables should purge only after their source ledger data is safely exported or retained as policy requires.
