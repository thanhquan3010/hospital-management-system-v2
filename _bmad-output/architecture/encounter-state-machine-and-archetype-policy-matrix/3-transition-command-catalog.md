# 3. Transition Command Catalog

These should map cleanly to Spring application services.

| Command | Typical From | Typical To | Primary Owner |
|---|---|---|---|
| `OpenEncounterCommand` | none | `REGISTERED` | `Encounter Lifecycle` |
| `CheckInEncounterCommand` | `REGISTERED` | `CHECKED_IN` | `Encounter Lifecycle` |
| `StartAssessmentCommand` | `CHECKED_IN` | `UNDER_ASSESSMENT` | `Encounter Lifecycle` |
| `StartConsultationCommand` | `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `Encounter Lifecycle` |
| `ActivateOrdersCommand` | `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `Encounter Lifecycle` + `Order Management` |
| `StartTreatmentCommand` | `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` |
| `RequestHandoffCommand` | `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `Encounter Lifecycle` |
| `AcceptHandoffCommand` | `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` |
| `MarkReadyForDischargeCommand` | `TREATMENT_IN_PROGRESS` or approved short path | `READY_FOR_DISCHARGE` | `Encounter Lifecycle` |
| `CloseEncounterCommand` | `READY_FOR_DISCHARGE` | `CLOSED` | `Encounter Lifecycle` |
| `ReopenEncounterCommand` | `CLOSED` | archetype-specific target | `Encounter Lifecycle` + `Safety Controls` |
