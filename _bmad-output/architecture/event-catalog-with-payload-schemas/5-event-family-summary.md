# 5. Event Family Summary

| Event Family | Immediate-Action Examples | Observational Examples |
|---|---|---|
| encounter workflow | `HandoffPending`, `DischargeBlocked`, `EncounterReopenRequested`, `EncounterReopened` | `EncounterOpened`, `EncounterCheckedIn`, `EncounterClosed` |
| order workflow | `CriticalOrderCreated`, `AbnormalLabResultReceived` | `OrderCreated`, `OrderUpdated`, `OrderCancelled`, `LabResultReceived` |
| safety | `MedicationConflictDetected`, `OverrideRequested`, `BreakGlassAccessUsed`, `DegradedModeEntered`, `ReconciliationRequired` | `DegradedModeCleared`, `ReconciliationCompleted` |
| tasks | `CriticalTaskCreated`, `CriticalTaskOverdue`, `TaskEscalated` | `TaskCompleted` |
