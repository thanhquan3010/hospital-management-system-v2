# 13. Spring Alignment

Recommended package alignment:

```text
com.hms.audit
  .api
  .application
  .domain
  .infrastructure
    .persistence
      .ledger
      .reporting
      .reconciliation
```

Recommended repository split:

- `DomainEventLedgerRepository`
- `AuditEventRecordRepository`
- `AccessAuditEntryRepository`
- `ReconciliationRecordRepository`
- `RetentionPolicyRepository`
- `AuditExportBatchRepository`

Recommended service responsibilities:

- `EventAppendService`
  validate and append immutable domain events

- `AuditQueryService`
  timeline, trace, and compliance query APIs

- `AuditReportService`
  export and summarization workflows

- `ReconciliationAuditService`
  reconciliation evidence and review reporting
