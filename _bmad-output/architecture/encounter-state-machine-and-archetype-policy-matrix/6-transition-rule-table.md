# 6. Transition Rule Table

This is the closest form to a Spring policy catalog.

| Rule ID | Command | From | To | Policy Outcome | Gate IDs | Owning Rule Module | Supporting Modules | Events Emitted |
|---|---|---|---|---|---|---|---|---|
| `ENC-001` | `OpenEncounterCommand` | none | `REGISTERED` | `ALLOW` | `GATE-PATIENT-VALID` | `Encounter Lifecycle` | `Patient Identity`, `Audit/Event Ledger` | `EncounterOpened` |
| `ENC-002` | `CheckInEncounterCommand` | `REGISTERED` | `CHECKED_IN` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterCheckedIn` |
| `ENC-003` | `StartAssessmentCommand` | `CHECKED_IN` | `UNDER_ASSESSMENT` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterAssessmentStarted` |
| `ENC-004` | `StartConsultationCommand` | `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `ALLOW` | `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterConsultationStarted` |
| `ENC-005` | `ActivateOrdersCommand` | `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `ALLOW` | `GATE-ORDER-CONTEXT`, `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Order Management`, `Safety Controls`, `Audit/Event Ledger` | `EncounterOrdersActivated`, `OrderWorkflowEnabled` |
| `ENC-006` | `StartTreatmentCommand` | `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `ALLOW` | `GATE-TREATMENT-READY`, `GATE-DEGRADED-MARK` | `Encounter Lifecycle` | `Order Management`, `Safety Controls`, `Audit/Event Ledger` | `EncounterTreatmentStarted` |
| `ENC-007` | `RequestHandoffCommand` | `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `ALLOW` | `GATE-HANDOFF-TARGET`, `GATE-HANDOFF-OPEN-TASKS` | `Encounter Lifecycle` | `Task Escalation`, `Safety Controls`, `Audit/Event Ledger` | `HandoffPending` |
| `ENC-008` | `AcceptHandoffCommand` | `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `ALLOW` | `GATE-HANDOFF-ACK` | `Encounter Lifecycle` | `Task Escalation`, `Audit/Event Ledger` | `HandoffAccepted`, `EncounterTreatmentResumed` |
| `ENC-009` | `MarkReadyForDischargeCommand` | `TREATMENT_IN_PROGRESS` | `READY_FOR_DISCHARGE` | `ALLOW` | `GATE-DISCHARGE-SAFETY`, `GATE-NO-BLOCKING-TASKS`, `GATE-HANDOFF-CLEAR`, `GATE-DEGRADED-DISCHARGE` | `Encounter Lifecycle` | `Safety Controls`, `Task Escalation`, `Order Management`, `Audit/Event Ledger` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `ENC-010` | `CloseEncounterCommand` | `READY_FOR_DISCHARGE` | `CLOSED` | `ALLOW` | `GATE-CLOSURE-SIGNOFF`, `GATE-AUDIT-COMPLETE`, `GATE-DEGRADED-CLOSE` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterClosed` |
| `ENC-011` | `ReopenEncounterCommand` | `CLOSED` | policy target | `REQUIRE_DUAL_APPROVAL` | `GATE-REOPEN-DUAL-APPROVAL`, `GATE-REOPEN-REASON` | `Encounter Lifecycle` | `Safety Controls`, `Audit/Event Ledger` | `EncounterReopenRequested`, `EncounterReopened` |
