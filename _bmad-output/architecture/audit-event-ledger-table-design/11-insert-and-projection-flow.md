# 11. Insert and Projection Flow

Recommended write flow:

1. emitting module publishes a `DomainEvent`
2. `EventAppendService` validates `event_type` against `audit.event_type_registry`
3. append service computes classification, natural dedupe hash, and content hash
4. append service inserts one row into `audit.domain_event_ledger`
5. projection updaters derive:
   `audit.audit_event_record`
   `audit.access_audit_entry` when applicable
   `audit.reconciliation_record` when applicable

Rules:

1. Projection updates may be retried safely.
2. Projection updates must be idempotent by `event_id`.
3. Projection tables may be rebuilt from the core ledger if needed.
