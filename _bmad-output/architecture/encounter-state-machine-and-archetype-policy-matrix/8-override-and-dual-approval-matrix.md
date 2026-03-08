# 8. Override and Dual Approval Matrix

| Transition | Trigger | Outcome | Required Actors | Owner | Events |
|---|---|---|---|---|---|
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | unresolved safety blocker | `REQUIRE_OVERRIDE` | attending doctor | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied`, `DischargeBlocked` |
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | unresolved critical task or forced discharge | `REQUIRE_DUAL_APPROVAL` when forced discharge policy applies | attending doctor + department admin | `Safety Controls` + `Task Escalation` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| `READY_FOR_DISCHARGE -> CLOSED` | degraded mode active | `REQUIRE_DUAL_APPROVAL` | clinician + admin/supervisor | `Safety Controls` | `OverrideRequested`, `OverrideGranted` or `OverrideDenied` |
| `CLOSED -> target reopen state` | any reopen | `REQUIRE_DUAL_APPROVAL` | doctor + admin/supervisor | `Safety Controls` | `EncounterReopenRequested`, `OverrideGranted` or `OverrideDenied`, `EncounterReopened` |
| any protected order modification during `TREATMENT_IN_PROGRESS` | high-risk medication/order change | `REQUIRE_OVERRIDE` or `REQUIRE_DUAL_APPROVAL` per safety rule | doctor or doctor + pharmacist | `Safety Controls` + `Order Management` | `OrderModificationBlocked`, `OverrideRequested`, `OverrideGranted` |
