# 2. Normalized Vocabulary

Use the approved event catalog as the source of truth for stored event names and classifications.

Important normalizations:

- `DegradedModeReconciled` is obsolete and must not appear in the ledger schema or registry.
  Use `DegradedModeCleared` and `ReconciliationCompleted`.

- Earlier cross-module drafts mention `EncounterStateChanged` and `TaskReassigned`, but they are not part of the approved v1 event catalog.
  The ledger table design should not create registry rows or special columns for non-cataloged events.
