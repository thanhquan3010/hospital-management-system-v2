# 14. Open Baseline Gaps

1. The current event catalog does not define all future access-control events mentioned in synthesis-level alerting, so `audit.access_audit_entry` is seeded primarily from `BreakGlassAccessUsed` in v1.
2. Some older design notes mention non-cataloged events such as `EncounterStateChanged`, `TaskReassigned`, and `DegradedModeReconciled`; those should not be inserted into the registry unless the catalog is formally expanded.
3. The baseline does not yet define a full export signing mechanism, so `signature_ref` is intentionally abstract and should be finalized when the export workflow is implemented.
4. If volume grows enough to require partitioning, introduce a global event identity registry before repartitioning the authoritative ledger.
