# Modular Monolith Module Breakdown

## Context

This breakdown assumes a single deployable modular monolith for the hospital management system v1:

- Backend: Java / Spring
- Frontend: React Vite
- Database: PostgreSQL
- Deployment posture: pilot-friendly stack is acceptable, but boundaries should stay portable enough for later hardening
- Domain center: `Encounter`
- Supporting truth centers: `Patient Identity`, `Task Accountability`, and `Audit/Event Ledger`

## Boundary Rules

1. Each module owns its own domain model and persistence tables.
2. Cross-module access happens only through module services or internal domain events.
3. No module writes directly into another module's tables.
4. The `Safety Controls` module can block or approve actions in other modules, but it does not take ownership of their domain records.
5. The `Audit/Event Ledger` module is append-only and authoritative for event history, but it does not own operational workflow state.
6. Shared kernel types should stay minimal: IDs, event envelopes, stable enums, and common value objects.

## Module Overview

### 1. Patient Identity

**Responsibilities**

- Own canonical patient identity and registration
- Validate patient uniqueness and identifier integrity
- Manage demographic updates and traceable identity corrections
- Provide authoritative patient lookup for downstream workflow modules

**Key Entities**

- `Patient`
- `PatientIdentifier`
- `RegistrationRecord`
- `DemographicProfile`
- `IdentityCorrection`

**Service Boundaries**

- `PatientRegistrationService`
- `PatientIdentityQueryService`
- `PatientIdentityUpdateService`
- `PatientIdentityValidationService`

**Owns**

- Patient master record
- External and internal identifiers
- Registration metadata

**Does Not Own**

- Encounter state
- Orders
- Tasks
- Clinical event history

### 2. Encounter Lifecycle

**Responsibilities**

- Own encounter creation, archetype, state machine, and transition rules
- Orchestrate encounter progression for outpatient, emergency, and inpatient contexts
- Track handoff states, discharge readiness, closure, and reopening
- Serve as the transactional root for clinically meaningful work

**Key Entities**

- `Encounter`
- `EncounterArchetype`
- `EncounterState`
- `EncounterTransition`
- `Handoff`
- `DischargeReview`

**Service Boundaries**

- `EncounterCommandService`
- `EncounterQueryService`
- `EncounterTransitionService`
- `HandoffService`
- `DischargeService`

**Owns**

- Encounter status and lifecycle transitions
- Encounter archetype rules
- Handoff state
- Discharge and closure decisions

**Does Not Own**

- Patient master identity
- Order truth
- Task truth
- Immutable event history

### 3. Order Management

**Responsibilities**

- Own clinical and operational orders across creation, update, cancellation, and fulfillment
- Support medication orders, lab orders, and imaging orders when enabled
- Coordinate fulfillment state with lab/pharmacy adapters
- Publish order events for safety checks and downstream work generation

**Key Entities**

- `Order`
- `OrderType`
- `OrderStatus`
- `MedicationOrder`
- `LabOrder`
- `OrderFulfillment`

**Service Boundaries**

- `OrderCommandService`
- `OrderQueryService`
- `OrderFulfillmentService`
- `OrderIntegrationService`

**Owns**

- Order state and lifecycle
- Fulfillment status
- Order cancellation and update history

**Does Not Own**

- Encounter transition rules
- Safety policy decisions
- Task escalation policy
- Audit/event persistence

### 4. Task Escalation

**Responsibilities**

- Own care-related tasks, deadlines, reassignment, prioritization, and escalation
- Track unresolved critical work across encounters
- Drive operational follow-up for overdue or blocked care activities
- Support nurse/supervisor dashboards and escalation workflows

**Key Entities**

- `CareTask`
- `TaskAssignment`
- `TaskPriority`
- `TaskDeadline`
- `EscalationRecord`

**Service Boundaries**

- `TaskCommandService`
- `TaskQueryService`
- `TaskAssignmentService`
- `TaskEscalationService`
- `TaskPrioritizationService`

**Owns**

- Task lifecycle
- Assignment and reassignment state
- Escalation chain and timeout rules

**Does Not Own**

- Encounter lifecycle
- Order lifecycle
- Safety override policy
- Immutable event history

### 5. Safety Controls

**Responsibilities**

- Evaluate medication, allergy, and order conflicts
- Enforce discharge blockers and guarded transition checks
- Manage override workflows and dual-approval paths where required
- Enforce break-glass access policy and post-event review triggers
- Apply degraded-mode restrictions and reconciliation gates

**Key Entities**

- `SafetyRule`
- `SafetyBlock`
- `OverrideRequest`
- `OverrideDecision`
- `BreakGlassSession`
- `ControlRestriction`

**Service Boundaries**

- `ConflictDetectionService`
- `OverrideApprovalService`
- `DischargeSafetyService`
- `BreakGlassAccessService`
- `DegradedModeControlService`

**Owns**

- Safety policy evaluation
- Override decision workflow
- Break-glass policy records
- Active control restrictions

**Does Not Own**

- Orders themselves
- Encounter state itself
- Task lifecycle itself
- Audit/event ledger storage

### 6. Audit / Event Ledger

**Responsibilities**

- Persist immutable domain and audit events
- Provide compliant event history, audit queries, and review exports
- Retain access events, override events, and reconciliation evidence
- Support audit summarization and compliance reporting

**Key Entities**

- `DomainEventRecord`
- `AuditEventRecord`
- `AccessAuditEntry`
- `ReconciliationRecord`
- `RetentionPolicy`

**Service Boundaries**

- `EventAppendService`
- `AuditQueryService`
- `AuditReportService`
- `ReconciliationAuditService`

**Owns**

- Immutable event storage
- Audit query/report views
- Retention metadata

**Does Not Own**

- Patient truth
- Encounter truth
- Order truth
- Task truth
- Safety policy logic

## Service Boundary Summary

The monolith should behave as six bounded modules, not six network services.

- `Patient Identity` exposes lookup and validation APIs to `Encounter Lifecycle` and `Order Management`
- `Encounter Lifecycle` exposes encounter context and transition commands to UI/application layers
- `Order Management` exposes order commands and queries; `Safety Controls` validates through APIs or subscribed events
- `Task Escalation` exposes task creation, completion, reassignment, and escalation APIs
- `Safety Controls` exposes decision APIs such as `canTransitionEncounter`, `canOverrideConflict`, and `canDischargeEncounter`
- `Audit/Event Ledger` exposes append/query/report interfaces but is never used as a transactional owner

## Event Interactions Between Modules

### Patient Identity -> Encounter Lifecycle

**Published Events**

- `PatientRegistered`
- `PatientIdentityUpdated`
- `DuplicateIdentityReviewRequested`

**Why**

- Encounter creation needs an authoritative patient context
- Identity changes must remain visible to active encounter views

### Encounter Lifecycle -> Order Management

**Published Events**

- `EncounterOpened`
- `EncounterStateChanged`
- `EncounterClosed`
- `EncounterReopened`

**Why**

- Orders must be scoped to a valid encounter
- Reopened encounters may re-enable order changes

### Encounter Lifecycle -> Task Escalation

**Published Events**

- `HandoffPending`
- `HandoffAccepted`
- `DischargeBlocked`
- `EncounterReadyForDischarge`

**Why**

- Handoffs and discharge readiness create or close operational tasks

### Order Management -> Safety Controls

**Published Events**

- `OrderCreated`
- `CriticalOrderCreated`
- `OrderUpdated`
- `OrderCancelled`
- `LabResultReceived`

**Why**

- Safety policy must evaluate orders and results without owning order records

### Safety Controls -> Encounter Lifecycle

**Published Events**

- `TransitionBlocked`
- `DischargeBlocked`
- `OverrideGranted`
- `OverrideDenied`
- `BreakGlassAccessUsed`
- `DegradedModeEntered`
- `DegradedModeReconciled`

**Why**

- Encounter state changes and closure must respect safety decisions and degraded-mode restrictions

### Order Management / Encounter Lifecycle -> Task Escalation

**Published Events**

- `CriticalOrderCreated`
- `AbnormalLabResultReceived`
- `HandoffPending`
- `EncounterStateChanged`

**Why**

- These events create, reprioritize, or escalate care tasks

### Task Escalation -> Encounter Lifecycle and Safety Controls

**Published Events**

- `CriticalTaskOverdue`
- `TaskEscalated`
- `TaskCompleted`
- `TaskReassigned`

**Why**

- Overdue tasks can block discharge or trigger safety escalations
- Completed tasks can release blockers

### All Modules -> Audit / Event Ledger

**Published Events**

- All business-significant domain events
- Access control and break-glass events
- Override approvals/denials
- Reconciliation events during degraded-mode recovery

**Why**

- Audit/Event Ledger is the single immutable record of meaningful actions and transitions

## Recommended Internal Package Structure

```text
com.hms
  .shared
    .events
    .ids
    .time
  .patientidentity
    .api
    .application
    .domain
    .infrastructure
  .encounter
    .api
    .application
    .domain
    .infrastructure
  .orders
    .api
    .application
    .domain
    .infrastructure
  .tasks
    .api
    .application
    .domain
    .infrastructure
  .safety
    .api
    .application
    .domain
    .infrastructure
  .audit
    .api
    .application
    .domain
    .infrastructure
```

## Design Notes

- Keep a single database, but segregate tables by module ownership and repository access.
- Prefer internal domain events over direct repository sharing.
- Put external integrations behind the owning module:
  - Lab/pharmacy adapters belong behind `Order Management`
  - SSO and access integrations belong behind `Safety Controls` or a thin auth layer feeding it
  - Notification adapters can subscribe to `Encounter` and `Task` events
- AI features should attach to owning modules, not become a separate core module:
  - note summarization in `Encounter Lifecycle`
  - task prioritization in `Task Escalation`
  - audit summarization in `Audit/Event Ledger`

## Immediate Next Design Artifacts

1. Encounter state machine and archetype policy matrix
2. Module API contracts for each bounded module
3. Domain event catalog with payload ownership
4. Table ownership map for PostgreSQL schemas
5. Role-to-module permission matrix
