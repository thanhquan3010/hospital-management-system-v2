# 7. Implementation Notes

1. Keep `eventType` as a constant returned by each concrete class, not an enum-derived display name.
2. Prefer constructor or factory validation that fails fast when required refs for a base type are missing.
3. Let the application layer stamp envelope metadata such as `correlationId`, `causationCommandId`, `operationalMode`, and `reconciliationRequired`.
4. Keep payload fields on the concrete class even when they duplicate IDs already present in `refs`; the catalog already requires that duplication in several cases such as `handoffId`, `overrideRequestId`, `degradedSessionId`, and `reconciliationJobId`.
5. Treat `TransitionBlockedEvent` as the single cross-module blocking type shared by encounter and safety publishers.
6. Keep `Patient Identity` and `Audit / Event Ledger` event packages intentionally sparse in v1 to stay aligned with the approved catalog instead of speculating beyond the baseline.
