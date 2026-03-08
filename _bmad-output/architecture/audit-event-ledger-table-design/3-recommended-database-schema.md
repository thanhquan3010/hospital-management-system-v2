# 3. Recommended Database Schema

Use a dedicated PostgreSQL schema:

```text
audit
```

Recommended v1 tables:

| Table | Purpose | Entity Mapping |
|---|---|---|
| `audit.retention_policy` | static retention and legal-hold metadata | `RetentionPolicy` |
| `audit.event_type_registry` | static event metadata from the approved catalog | support table |
| `audit.domain_event_ledger` | authoritative append-only event store | `DomainEventRecord` |
| `audit.audit_event_record` | denormalized audit/report projection for review and export workflows | `AuditEventRecord` |
| `audit.access_audit_entry` | security/compliance projection for break-glass and future access events | `AccessAuditEntry` |
| `audit.reconciliation_record` | reconciliation job projection and evidence summary | `ReconciliationRecord` |
| `audit.audit_export_batch` | tamper-evident audit export manifest | support table |
