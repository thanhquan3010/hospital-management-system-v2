# 7. Safety Gate Catalog

These are explicit policy checks that should become services or domain policies.

| Gate ID | Purpose | Policy | Owner Module | Supporting Modules | Failure Event |
|---|---|---|---|---|---|
| `GATE-PATIENT-VALID` | Encounter may open only for a valid canonical patient | `BLOCK` | `Patient Identity` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-HANDOFF-TARGET` | Handoff requires explicit receiving role/user target | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `TransitionBlocked` |
| `GATE-HANDOFF-OPEN-TASKS` | Handoff creates/updates accountability tasks | `BLOCK` if accountability context absent | `Task Escalation` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-HANDOFF-ACK` | Handoff cannot complete without explicit acceptance | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `HandoffAcknowledgmentMissing`, `TransitionBlocked` |
| `GATE-DISCHARGE-SAFETY` | Safety blockers, unresolved medication/allergy/order conflicts must be cleared | `BLOCK` or `REQUIRE_OVERRIDE` | `Safety Controls` | `Order Management` | `DischargeBlocked` |
| `GATE-NO-BLOCKING-TASKS` | Critical care tasks must be complete or explicitly overridden | `BLOCK` or `REQUIRE_OVERRIDE` | `Task Escalation` | `Safety Controls` | `DischargeBlocked`, `CriticalTaskOverdue` |
| `GATE-HANDOFF-CLEAR` | No open pending handoff on discharge path | `BLOCK` | `Encounter Lifecycle` | `Task Escalation` | `DischargeBlocked` |
| `GATE-CLOSURE-SIGNOFF` | Closure requires accountable clinician sign-off | `BLOCK` | `Encounter Lifecycle` | `Safety Controls` | `TransitionBlocked` |
| `GATE-AUDIT-COMPLETE` | Closure requires durable audit append success | `BLOCK` | `Audit/Event Ledger` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-REOPEN-DUAL-APPROVAL` | Reopen requires doctor + admin/supervisor approval | `REQUIRE_DUAL_APPROVAL` | `Safety Controls` | `Encounter Lifecycle` | `OverrideDenied` |
| `GATE-REOPEN-REASON` | Reopen reason is mandatory and traceable | `BLOCK` | `Safety Controls` | `Audit/Event Ledger` | `TransitionBlocked` |
| `GATE-ORDER-CONTEXT` | Orders may activate only with valid encounter and actor context | `BLOCK` | `Order Management` | `Encounter Lifecycle` | `TransitionBlocked` |
| `GATE-TREATMENT-READY` | Treatment should not start without active relevant orders or treatment plan | `BLOCK` | `Encounter Lifecycle` | `Order Management` | `TransitionBlocked` |
| `GATE-DEGRADED-MARK` | Transition during degraded mode is allowed only if visibly marked for later reconciliation | `ALLOW` with mandatory marker | `Safety Controls` | `Audit/Event Ledger` | `TransitionMarkedForReconciliation` |
| `GATE-DEGRADED-DISCHARGE` | Discharge progression in degraded mode is restricted | `REQUIRE_OVERRIDE` | `Safety Controls` | `Encounter Lifecycle`, `Audit/Event Ledger` | `TransitionBlocked`, `OverrideRequested` |
| `GATE-DEGRADED-CLOSE` | Encounter closure in degraded mode is strongly restricted | `REQUIRE_DUAL_APPROVAL` | `Safety Controls` | `Encounter Lifecycle`, `Audit/Event Ledger` | `TransitionBlocked`, `OverrideRequested` |
