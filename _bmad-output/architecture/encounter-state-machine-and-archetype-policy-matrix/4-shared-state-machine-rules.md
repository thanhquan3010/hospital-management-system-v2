# 4. Shared State Machine Rules

## Shared Allowed Transitions

These transitions exist across v1, subject to archetype-specific policy.

| From | To | Command | Base Policy |
|---|---|---|---|
| none | `REGISTERED` | `OpenEncounterCommand` | `ALLOW` |
| `REGISTERED` | `CHECKED_IN` | `CheckInEncounterCommand` | `ALLOW` |
| `CHECKED_IN` | `UNDER_ASSESSMENT` | `StartAssessmentCommand` | `ALLOW` |
| `UNDER_ASSESSMENT` | `UNDER_CONSULTATION` | `StartConsultationCommand` | `ALLOW` |
| `UNDER_CONSULTATION` | `ORDERS_ACTIVE` | `ActivateOrdersCommand` | `ALLOW` |
| `ORDERS_ACTIVE` | `TREATMENT_IN_PROGRESS` | `StartTreatmentCommand` | `ALLOW` |
| `TREATMENT_IN_PROGRESS` | `HANDOFF_PENDING` | `RequestHandoffCommand` | `ALLOW` |
| `HANDOFF_PENDING` | `TREATMENT_IN_PROGRESS` | `AcceptHandoffCommand` | `ALLOW` |
| `TREATMENT_IN_PROGRESS` | `READY_FOR_DISCHARGE` | `MarkReadyForDischargeCommand` | `ALLOW` |
| `READY_FOR_DISCHARGE` | `CLOSED` | `CloseEncounterCommand` | `ALLOW` |
| `CLOSED` | archetype-specific reopen target | `ReopenEncounterCommand` | `REQUIRE_DUAL_APPROVAL` |

## Shared Blocked Transitions

These should be blocked universally in v1 unless a future policy explicitly adds support.

| Blocked Transition | Reason | Owner |
|---|---|---|
| `REGISTERED -> UNDER_CONSULTATION` | Intake/assessment path cannot be skipped by default | `Encounter Lifecycle` |
| `CHECKED_IN -> ORDERS_ACTIVE` | Consultation context required before activating orders | `Encounter Lifecycle` |
| `HANDOFF_PENDING -> READY_FOR_DISCHARGE` | Responsibility must be accepted before discharge progression | `Encounter Lifecycle` |
| `any non-READY_FOR_DISCHARGE -> CLOSED` | Closure without discharge checkpoint is unsafe | `Encounter Lifecycle` + `Safety Controls` |
| `CLOSED -> any state without dual approval` | Reopening is exceptional | `Encounter Lifecycle` + `Safety Controls` |
| any backward transition not explicitly listed | Prevents ambiguous workflow reversal | `Encounter Lifecycle` |
