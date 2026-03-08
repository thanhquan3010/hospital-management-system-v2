# 5. Archetype Policy Matrix

This matrix captures where outpatient, emergency, and inpatient differ.

## 5.1 Core Transition Policy Matrix

| Transition | Outpatient Consultation | Emergency Visit | Inpatient Admission | Owner Module | Primary Events |
|---|---|---|---|---|---|
| `REGISTERED -> CHECKED_IN` | required | required, high urgency SLA | required | `Encounter Lifecycle` | `EncounterOpened`, `EncounterCheckedIn` |
| `CHECKED_IN -> UNDER_ASSESSMENT` | allowed, may be brief | required and urgent | required | `Encounter Lifecycle` | `EncounterAssessmentStarted` |
| `UNDER_ASSESSMENT -> UNDER_CONSULTATION` | required | required | required | `Encounter Lifecycle` | `EncounterConsultationStarted` |
| `UNDER_CONSULTATION -> ORDERS_ACTIVE` | allowed when orders needed | common and time-sensitive | common | `Encounter Lifecycle` + `Order Management` | `EncounterOrdersActivated`, `OrderCreated` |
| `ORDERS_ACTIVE -> TREATMENT_IN_PROGRESS` | optional if in-visit treatment is needed | common | common and often long-lived | `Encounter Lifecycle` | `EncounterTreatmentStarted` |
| `TREATMENT_IN_PROGRESS -> HANDOFF_PENDING` | blocked by default; allowed only for internal transfer/referral | allowed and monitored strictly | allowed and common | `Encounter Lifecycle` | `HandoffPending` |
| `HANDOFF_PENDING -> TREATMENT_IN_PROGRESS` | allowed on explicit acceptance | allowed on explicit acceptance | allowed on explicit acceptance; may repeat many times | `Encounter Lifecycle` | `HandoffAccepted`, `EncounterTreatmentResumed` |
| `TREATMENT_IN_PROGRESS -> READY_FOR_DISCHARGE` | allowed after safety checks | allowed after stronger emergency completion checks | allowed after discharge-readiness workflow | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `READY_FOR_DISCHARGE -> CLOSED` | allowed with accountable clinician sign-off | allowed with accountable clinician sign-off | allowed with discharge sign-off and final review | `Encounter Lifecycle` + `Safety Controls` | `EncounterClosed` |
| `CLOSED -> target reopen state` | target `UNDER_CONSULTATION` | target `TREATMENT_IN_PROGRESS` | target `TREATMENT_IN_PROGRESS` | `Encounter Lifecycle` + `Safety Controls` | `EncounterReopenRequested`, `EncounterReopened` |

## 5.2 Archetype-Specific Shortcuts and Constraints

| Policy | Outpatient Consultation | Emergency Visit | Inpatient Admission | Owner | Events |
|---|---|---|---|---|---|
| `UNDER_CONSULTATION -> READY_FOR_DISCHARGE` | allowed if no active orders, no administered treatment, and no blockers | blocked | blocked | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| `ORDERS_ACTIVE -> READY_FOR_DISCHARGE` | allowed if orders are take-home or external follow-up only | blocked by default | blocked by default | `Encounter Lifecycle` + `Safety Controls` | `EncounterReadyForDischarge` or `DischargeBlocked` |
| repeated `TREATMENT_IN_PROGRESS <-> HANDOFF_PENDING` | uncommon | allowed | expected and common | `Encounter Lifecycle` + `Task Escalation` | `HandoffPending`, `HandoffAccepted`, `CriticalTaskOverdue` |
| emergency critical order escalation | not special | immediate action required | standard inpatient urgency rules | `Order Management` + `Safety Controls` + `Task Escalation` | `CriticalOrderCreated`, `OrderImmediateActionRequired` |
