# 5.2 Encounter Lifecycle

Emitting module: `Encounter Lifecycle`
Suggested `sourceModule`: `encounter`

- `EncounterOpenedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `archetype`, `toState`, `openedAt`
  Consumers: `Order Management`, `Audit/Event Ledger`, encounter read models

- `EncounterCheckedInEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `checkedInAt`
  Consumers: encounter projections, `Audit/Event Ledger`, queue dashboards

- `EncounterAssessmentStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `assessmentStartedAt`
  Consumers: encounter read models, `Audit/Event Ledger`

- `EncounterConsultationStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `consultationStartedAt`
  Consumers: `Order Management`, encounter read models, `Audit/Event Ledger`

- `EncounterOrdersActivatedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `activatedAt`, `initialOrderScope`
  Consumers: `Order Management`, encounter projections, `Audit/Event Ledger`

- `EncounterTreatmentStartedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `treatmentStartedAt`
  Consumers: `Task Escalation`, encounter read models, `Audit/Event Ledger`

- `HandoffPendingEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, `causationCommandId`
  Payload: `handoffId`, `encounterVersion`, `fromState`, `toState`, `targetRole`, `targetUserId`, `urgency`, `requestedAt`, `timeoutAt`, `clinicalSummary`
  Consumers: `Task Escalation`, notification routing, encounter read models, `Audit/Event Ledger`

- `HandoffAcknowledgmentMissingEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, correlation required, `causationEventId` recommended
  Payload: `handoffId`, `timeoutAt`, `targetRole`, `escalationLevel`
  Consumers: `Task Escalation`, notifications, supervisor dashboards, `Audit/Event Ledger`

- `HandoffAcceptedEvent extends AbstractHandoffEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `refs.handoffId`, `causationCommandId`, optional `causationEventId`
  Payload: `handoffId`, `encounterVersion`, `fromState`, `toState`, `acceptedAt`, `receivingRole`, `receivingUserId`
  Consumers: `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`

- `DischargeBlockedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, correlation required, command causation when API-triggered
  Payload: `encounterVersion`, `attemptedFromState`, `attemptedToState`, `gateIds`, `blockingCodes`
  Consumers: doctor UI, `Task Escalation`, notifications, `Audit/Event Ledger`
  Ownership note: emitted by `Encounter Lifecycle` with `Safety Controls` decision context.

- `EncounterReadyForDischargeEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `readyAt`
  Consumers: encounter read models, discharge workflow UI, `Audit/Event Ledger`

- `EncounterClosedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `fromState`, `toState`, `closedAt`, `finalDisposition`
  Consumers: encounter read models, `Order Management`, `Task Escalation`, `Audit/Event Ledger`

- `EncounterReopenRequestedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, `causationCommandId`
  Payload: `encounterVersion`, `targetState`, `reasonCode`, `reasonText`, `requestedAt`
  Consumers: `Safety Controls`, approval workflow UI, `Audit/Event Ledger`

- `EncounterReopenedEvent extends AbstractPatientEncounterEvent`
  Envelope: `refs.encounterId`, `refs.patientId`, correlation required, typically `causationCommandId` and `causationEventId`
  Payload: `encounterVersion`, `fromState`, `toState`, `reopenedAt`, `reasonCode`
  Consumers: `Order Management`, `Task Escalation`, encounter read models, notifications, `Audit/Event Ledger`
  Ref note: `refs.overrideRequestId` is optional when reopen flowed through override approval.

- `TransitionBlockedEvent extends AbstractEncounterScopedEvent`
  Envelope: `refs.encounterId`, correlation required, `patientId` recommended, command causation when API-triggered
  Payload: `attemptedTransition`, `gateIds`, `blockingCodes`
  Consumers: `Audit/Event Ledger`, metrics/monitoring, UI error projection
  Ownership note: this is a shared blocking event and may be emitted by either `Encounter Lifecycle` or `Safety Controls`.
