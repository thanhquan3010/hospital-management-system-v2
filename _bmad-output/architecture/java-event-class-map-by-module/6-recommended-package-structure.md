# 6. Recommended Package Structure

Replace `<root>` with the actual Java base package when the backend module exists.

- `<root>.shared.events.api`
  `DomainEvent`, `AbstractDomainEvent`, `EntityRefs`, `ActorSourceType`, `OperationalMode`, `SourceModule`

- `<root>.shared.events.api.base`
  `AbstractEncounterScopedEvent`, `AbstractPatientEncounterEvent`, `AbstractHandoffEvent`, `AbstractOrderEvent`, `AbstractTaskEvent`, `AbstractOverrideWorkflowEvent`, `AbstractDegradedModeEvent`, `AbstractReconciliationEvent`

- `<root>.shared.events.api.blocking`
  `TransitionBlockedEvent`

- `<root>.modules.patientidentity.events.api`
  Reserved for future patient identity event classes

- `<root>.modules.encounter.events.api`
  `EncounterOpenedEvent`, `EncounterCheckedInEvent`, `EncounterAssessmentStartedEvent`, `EncounterConsultationStartedEvent`, `EncounterOrdersActivatedEvent`, `EncounterTreatmentStartedEvent`, `HandoffPendingEvent`, `HandoffAcknowledgmentMissingEvent`, `HandoffAcceptedEvent`, `DischargeBlockedEvent`, `EncounterReadyForDischargeEvent`, `EncounterClosedEvent`, `EncounterReopenRequestedEvent`, `EncounterReopenedEvent`

- `<root>.modules.order.events.api`
  `OrderCreatedEvent`, `CriticalOrderCreatedEvent`, `OrderUpdatedEvent`, `OrderCancelledEvent`, `LabResultReceivedEvent`, `AbnormalLabResultReceivedEvent`

- `<root>.modules.task.events.api`
  `CriticalTaskCreatedEvent`, `CriticalTaskOverdueEvent`, `TaskEscalatedEvent`, `TaskCompletedEvent`

- `<root>.modules.safety.events.api`
  `DischargeBlockClearedEvent`, `MedicationConflictDetectedEvent`, `AllergyConflictDetectedEvent`, `OrderConflictDetectedEvent`, `OverrideRequestedEvent`, `OverrideGrantedEvent`, `OverrideDeniedEvent`, `BreakGlassAccessUsedEvent`, `DegradedModeEnteredEvent`, `DegradedModeClearedEvent`, `TransitionMarkedForReconciliationEvent`, `ReconciliationRequiredEvent`, `ReconciliationCompletedEvent`, `UnresolvedReconciliationGapDetectedEvent`

- `<root>.modules.<module>.events.internal`
  Module-local publishers, event factories, and event mappers. No cross-module imports should target this package.

- `<root>.modules.<module>.events.handlers`
  `@TransactionalEventListener` consumers local to a module.

- `<root>.modules.audit.ledger.listeners`
  Append listeners and audit projectors that consume every `DomainEvent`.
