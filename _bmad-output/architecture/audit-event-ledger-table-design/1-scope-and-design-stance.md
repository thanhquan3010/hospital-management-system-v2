# 1. Scope and Design Stance

1. `Audit / Event Ledger` owns immutable event storage and audit query/report views, but never becomes the transactional owner of patient, encounter, order, task, or safety state.
2. All business-significant domain events append into one authoritative ledger table.
3. Additional audit tables are projections or support tables that exist to make review, reporting, access audit, reconciliation review, and retention management practical.
4. The core ledger is append-only. Corrections happen by new events, never by updating or deleting prior ledger rows.
5. Store both queryable scalar envelope columns and the original event JSON so the ledger is practical for reporting and faithful to the event contract.
6. Keep the physical design portable to plain PostgreSQL without requiring vendor-specific managed-service features.
