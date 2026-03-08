# 10. Event Emission Model by Transition

This is the event contract shape implied by the state machine.

| Transition | Primary Domain Event | Secondary Events | Event Owner |
|---|---|---|---|
| open encounter | `EncounterOpened` | `AuditEventAppended` | `Encounter Lifecycle` |
| check in | `EncounterCheckedIn` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| start assessment | `EncounterAssessmentStarted` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| start consultation | `EncounterConsultationStarted` | `TransitionMarkedForReconciliation` when degraded | `Encounter Lifecycle` |
| activate orders | `EncounterOrdersActivated` | `OrderWorkflowEnabled` | `Encounter Lifecycle` |
| start treatment | `EncounterTreatmentStarted` | `CriticalOrderCreated` may already exist from `Order Management` | `Encounter Lifecycle` |
| request handoff | `HandoffPending` | `TaskCreated`, `HandoffAcknowledgmentTimerStarted` | `Encounter Lifecycle` |
| accept handoff | `HandoffAccepted` | `EncounterTreatmentResumed` | `Encounter Lifecycle` |
| ready for discharge | `EncounterReadyForDischarge` | `DischargeBlocked`, `OverrideRequested`, `OverrideGranted` | `Encounter Lifecycle` with `Safety Controls` decisions |
| close encounter | `EncounterClosed` | `AuditEventAppended` | `Encounter Lifecycle` |
| reopen encounter | `EncounterReopenRequested`, `EncounterReopened` | `OverrideGranted` or `OverrideDenied` | `Encounter Lifecycle` with `Safety Controls` decisions |
