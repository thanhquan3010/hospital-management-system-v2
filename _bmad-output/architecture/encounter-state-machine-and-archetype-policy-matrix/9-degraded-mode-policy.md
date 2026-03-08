# 9. Degraded Mode Policy

Degraded mode is a safety context, not an encounter state.

## Allowed During Degraded Mode

| Transition | Policy | Reason | Owner | Events |
|---|---|---|---|---|
| `REGISTERED -> CHECKED_IN` | `ALLOW` with reconciliation marker | intake cannot stop completely | `Safety Controls` + `Encounter Lifecycle` | `DegradedModeEntered`, `TransitionMarkedForReconciliation`, `EncounterCheckedIn` |
| `CHECKED_IN -> UNDER_ASSESSMENT` | `ALLOW` with reconciliation marker | urgent care flow must continue | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterAssessmentStarted` |
| `UNDER_ASSESSMENT -> UNDER_CONSULTATION` | `ALLOW` with reconciliation marker | consultation cannot be blocked by noncritical degradation | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterConsultationStarted` |
| `UNDER_CONSULTATION -> ORDERS_ACTIVE` | `ALLOW` only if essential order workflow is available; otherwise `BLOCK` | prevents silent order loss | `Safety Controls` + `Order Management` | `TransitionMarkedForReconciliation` or `TransitionBlocked` |
| `ORDERS_ACTIVE -> TREATMENT_IN_PROGRESS` | `ALLOW` with reconciliation marker | treatment may need to proceed while records are reconciled later | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `EncounterTreatmentStarted` |
| `TREATMENT_IN_PROGRESS -> HANDOFF_PENDING` | `ALLOW` with reconciliation marker | patient responsibility transfer may still be required | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `HandoffPending` |
| `HANDOFF_PENDING -> TREATMENT_IN_PROGRESS` | `ALLOW` with reconciliation marker | explicit acceptance still required | `Safety Controls` + `Encounter Lifecycle` | `TransitionMarkedForReconciliation`, `HandoffAccepted` |

## Restricted During Degraded Mode

| Transition | Policy | Reason | Owner | Events |
|---|---|---|---|---|
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | `REQUIRE_OVERRIDE` | discharge in degraded mode increases safety risk | `Safety Controls` | `OverrideRequested`, `DischargeBlocked` or `EncounterReadyForDischarge` |
| `READY_FOR_DISCHARGE -> CLOSED` | `REQUIRE_DUAL_APPROVAL` | closure while degraded can hide unresolved reconciliation gaps | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| any transition when reconciliation gap is unresolved and policy says stop | `BLOCK` | prevents unsafe progression on missing data | `Safety Controls` | `UnresolvedReconciliationGapDetected`, `TransitionBlocked` |
