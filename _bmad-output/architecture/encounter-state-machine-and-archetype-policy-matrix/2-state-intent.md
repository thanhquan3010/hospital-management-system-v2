# 2. State Intent

| State | Intent | Owning Module |
|---|---|---|
| `REGISTERED` | Encounter exists and is linked to a valid patient identity | `Encounter Lifecycle` |
| `CHECKED_IN` | Patient has arrived and operational intake is complete enough to begin care flow | `Encounter Lifecycle` |
| `UNDER_ASSESSMENT` | Initial triage, intake assessment, or nursing evaluation is in progress | `Encounter Lifecycle` |
| `UNDER_CONSULTATION` | Clinician consultation/decision-making is active | `Encounter Lifecycle` |
| `ORDERS_ACTIVE` | Encounter has active orders requiring tracking or fulfillment | `Encounter Lifecycle` owns state, `Order Management` owns orders |
| `TREATMENT_IN_PROGRESS` | Treatment or execution phase is underway | `Encounter Lifecycle` |
| `HANDOFF_PENDING` | Responsibility transfer is requested and awaiting acceptance | `Encounter Lifecycle` |
| `READY_FOR_DISCHARGE` | Encounter passed workflow progression and is waiting for accountable closure | `Encounter Lifecycle` |
| `CLOSED` | Encounter is complete and no ordinary transitions may occur | `Encounter Lifecycle` |
