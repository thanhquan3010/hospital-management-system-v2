# 4.1 Encounter Lifecycle Events

## `EncounterOpened`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a new encounter has been created for a valid patient and entered the workflow in `REGISTERED`
- Emitted when: `OpenEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `archetype`, `toState`, `openedAt`
- Optional payload fields: `reason`, `sourceChannel`, `registrationSource`
- Actor/system source rules: human actor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: `operationalMode` required, usually `NORMAL`
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, `Audit/Event Ledger`, encounter read models
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterCheckedIn`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: patient arrival has been acknowledged and the encounter has moved to `CHECKED_IN`
- Emitted when: `CheckInEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `checkedInAt`
- Optional payload fields: `arrivalMethod`, `notes`
- Actor/system source rules: human actor; receptionist or nurse typically
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded transitions must set `reconciliationRequired=true`
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter projections, `Audit/Event Ledger`, queue dashboards
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterAssessmentStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: intake/triage assessment has started
- Emitted when: `StartAssessmentCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `assessmentStartedAt`
- Optional payload fields: `assessmentType`, `notes`
- Actor/system source rules: human actor, typically nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded transitions must be marked
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterConsultationStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: clinician consultation has become the active encounter phase
- Emitted when: `StartConsultationCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `consultationStartedAt`
- Optional payload fields: `consultingRole`, `notes`
- Actor/system source rules: human actor, nurse or doctor
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterOrdersActivated`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the encounter has entered an order-capable workflow phase and order handling is now active
- Emitted when: `ActivateOrdersCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `activatedAt`, `initialOrderScope`
- Optional payload fields: `activationReason`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded mode may mark reconciliation
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Order Management`, encounter projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterTreatmentStarted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the encounter is now in active treatment execution
- Emitted when: `StartTreatmentCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `treatmentStartedAt`
- Optional payload fields: `treatmentIntent`, `notes`
- Actor/system source rules: human actor, doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Task Escalation`, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `HandoffPending`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: responsibility transfer has been requested and is waiting for explicit acceptance
- Emitted when: `RequestHandoffCommand` succeeds
- Required payload fields: `handoffId`, `encounterVersion`, `fromState`, `toState`, `targetRole`, `targetUserId`, `urgency`, `requestedAt`, `timeoutAt`, `clinicalSummary`
- Optional payload fields: `openOrderIds`, `pendingTaskIds`, `blockers`
- Actor/system source rules: human actor, currently responsible doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; degraded handoffs require reconciliation marker
- Related entity references: `encounterId`, `patientId`, `handoffId` required; `orderId` and `taskId` optional via lists
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Task Escalation`, notification routing, encounter read models, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `HandoffAcknowledgmentMissing`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the receiving role did not acknowledge a pending handoff within SLA
- Emitted when: handoff timeout job or scheduler detects missed acknowledgment
- Required payload fields: `handoffId`, `timeoutAt`, `targetRole`, `escalationLevel`
- Optional payload fields: `targetUserId`, `lastReminderAt`
- Actor/system source rules: system actor
- Correlation/causation fields: requires `correlationId`; `causationEventId` should reference `HandoffPending`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `handoffId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Task Escalation`, notifications, supervisor dashboards, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + escalationLevel + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `HandoffAccepted`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: the receiving clinician has explicitly accepted responsibility
- Emitted when: `AcceptHandoffCommand` succeeds
- Required payload fields: `handoffId`, `encounterVersion`, `fromState`, `toState`, `acceptedAt`, `receivingRole`, `receivingUserId`
- Optional payload fields: `comment`
- Actor/system source rules: human actor, receiving doctor or nurse
- Correlation/causation fields: requires `correlationId`, `causationCommandId`; may include `causationEventId` for original handoff
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `handoffId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `handoffId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `DischargeBlocked`

- Owning/emitting module: `Encounter Lifecycle` with `Safety Controls` decision context
- Business meaning: transition to discharge-ready or closure was blocked by one or more gates
- Emitted when: discharge safety gates or blocking task gates fail
- Required payload fields: `encounterVersion`, `attemptedFromState`, `attemptedToState`, `gateIds`, `blockingCodes`
- Optional payload fields: `overrideEligible`, `blockingTaskIds`, `blockingOrderIds`, `details`
- Actor/system source rules: usually human actor initiated; system may emit during scheduled discharge validation
- Correlation/causation fields: requires `correlationId`; command-caused when triggered from API
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required; `taskId` and `orderId` optional via lists
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, `Task Escalation`, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType + gateIds hash`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `DischargeBlockCleared`

- Owning/emitting module: `Safety Controls`
- Business meaning: a previously blocking discharge condition has been resolved
- Emitted when: all relevant discharge blockers are cleared or an approved override has neutralized them
- Required payload fields: `encounterVersion`, `clearedGateIds`, `clearedAt`
- Optional payload fields: `clearedByAction`, `overrideRequestId`
- Actor/system source rules: human actor or system handler depending on cause
- Correlation/causation fields: requires `correlationId`; typically caused by task completion, conflict resolution, or override decision
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required; `overrideRequestId` optional
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: doctor UI, encounter projections, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + eventType + clearedGateIds hash + encounterVersion`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterReadyForDischarge`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: encounter has satisfied readiness rules and is eligible for closure
- Emitted when: `MarkReadyForDischargeCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `readyAt`
- Optional payload fields: `dischargeChecklistVersion`, `summary`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; should not normally occur in degraded mode without approved override path
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, discharge workflow UI, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterClosed`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: encounter has completed closure and ordinary workflow changes are no longer permitted
- Emitted when: `CloseEncounterCommand` succeeds
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `closedAt`, `finalDisposition`
- Optional payload fields: `closureSummary`
- Actor/system source rules: human actor, doctor only
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required; closure in degraded mode should be exceptional
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: encounter read models, `Order Management`, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterReopenRequested`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a closed encounter has entered exceptional reopen review
- Emitted when: `ReopenEncounterCommand` is submitted and dual approval or validation is still pending
- Required payload fields: `encounterVersion`, `targetState`, `reasonCode`, `reasonText`, `requestedAt`
- Optional payload fields: `requestedApproverIds`
- Actor/system source rules: human actor, doctor/admin/supervisor
- Correlation/causation fields: requires `correlationId`, `causationCommandId`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Safety Controls`, approval workflow UI, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `EncounterReopened`

- Owning/emitting module: `Encounter Lifecycle`
- Business meaning: a previously closed encounter is active again in its approved target state
- Emitted when: reopen approvals succeed and the encounter is actually reopened
- Required payload fields: `encounterVersion`, `fromState`, `toState`, `reopenedAt`, `reasonCode`
- Optional payload fields: `supersededArtifactIds`, `overrideRequestId`
- Actor/system source rules: human actor with approved workflow
- Correlation/causation fields: requires `correlationId`; should include both `causationCommandId` and `causationEventId=EncounterReopenRequested`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `overrideRequestId` optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: `Order Management`, `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + encounterVersion + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `TransitionBlocked`

- Owning/emitting module: module that evaluated the blocking gate, usually `Safety Controls` or `Encounter Lifecycle`
- Business meaning: a requested transition could not proceed due to state, permission, or policy violation
- Emitted when: a protected transition is rejected after policy evaluation
- Required payload fields: `attemptedTransition`, `gateIds`, `blockingCodes`
- Optional payload fields: `details`, `overrideEligible`
- Actor/system source rules: human or system depending on trigger source
- Correlation/causation fields: requires `correlationId`; command-caused when originating from API
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId` recommended
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: `Audit/Event Ledger`, metrics/monitoring, UI error projection
- Audit sensitivity: `MEDIUM`
- Idempotency / deduplication expectations: `encounterId + attemptedTransition + gateIds hash + correlationId`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`
