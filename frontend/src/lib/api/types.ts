export type StaffRole = 'RECEPTIONIST' | 'NURSE' | 'DOCTOR'
export type PatientGender = 'MALE' | 'FEMALE' | 'OTHER'
export type OperationalMode = 'NORMAL' | 'DEGRADED'
export type HandoffUrgency = 'ROUTINE' | 'HIGH' | 'CRITICAL'
export type HandoffStatus = 'PENDING' | 'ACCEPTED' | 'WITHDRAWN' | 'EXPIRED'

export type EncounterState =
  | 'REGISTERED'
  | 'CHECKED_IN'
  | 'UNDER_ASSESSMENT'
  | 'UNDER_CONSULTATION'
  | 'ORDERS_ACTIVE'
  | 'TREATMENT_IN_PROGRESS'
  | 'HANDOFF_PENDING'
  | 'READY_FOR_DISCHARGE'
  | 'CLOSED'

export type EncounterArchetype =
  | 'OUTPATIENT_CONSULTATION'
  | 'EMERGENCY_VISIT'
  | 'INPATIENT_ADMISSION'

export type CommandOutcome =
  | 'APPLIED'
  | 'BLOCKED'
  | 'REQUIRES_OVERRIDE'
  | 'REQUIRES_DUAL_APPROVAL'
  | 'ACCEPTED_ASYNC'

export interface ActorContext {
  actorId: string
  role: StaffRole
  departmentId: string
}

export interface BlockingReason {
  code: string
  message: string
  ownerModule: string
  severity: string
}

export interface RequiredApproval {
  approvalType: string
  requiredRoles: string[]
  reason: string
}

export interface EventReference {
  eventId: string
  eventType: string
  sourceModule: string
}

export interface CommandResult {
  commandId: string
  encounterId: string
  transitionType: string
  fromState: EncounterState | null
  toState: EncounterState | null
  outcome: CommandOutcome
  gateIds: string[]
  blockingReasons: BlockingReason[]
  requiredApprovals: RequiredApproval[]
  emittedEvents: EventReference[]
  reconciliationRequired: boolean
  auditReference: string
  encounterVersion: number
}

export interface PatientSummary {
  id: string
  hospitalNumber: string
  fullName: string
  normalizedName?: string
  dateOfBirth: string
  gender: PatientGender
  primaryIdentifier: string
}

export interface RegisterPatientInput {
  hospitalNumber: string
  fullName: string
  dateOfBirth: string
  gender: PatientGender
  primaryIdentifier: string
}

export interface TimelineEvent {
  id: string
  label: string
  description: string
  eventType: string
  at: string
  actorRole: StaffRole | 'SYSTEM'
}

export interface EncounterHandoff {
  handoffId: string
  targetRole: StaffRole
  targetUserId?: string | null
  targetDepartmentId?: string | null
  urgency: HandoffUrgency
  clinicalSummary: string
  openOrderIds: string[]
  pendingTaskIds: string[]
  blockers: string[]
  status: HandoffStatus
  requestedAt: string
  timeoutAt?: string | null
  acceptedAt?: string | null
  acceptedBy?: string | null
  acceptComment?: string | null
}

export interface EncounterDischarge {
  dischargeNoteCompleted: boolean
  followUpInstructionsPresent: boolean
  prescriptionReviewed: boolean
  labResultsReviewed: boolean
  patientIdentityVerified: boolean
  readyAt?: string | null
  closedAt?: string | null
  closureSummary?: string | null
  finalDisposition?: string | null
}

export interface TaskSummary {
  id: string
  type: string
  status: string
  priority: string
  assigneeRole?: string | null
  assigneeUserId?: string | null
  title: string
  description: string
  createdAt: string
}

export interface EncounterWorklistItem {
  id: string
  patientId: string
  patientName: string
  patientHospitalNumber: string
  state: EncounterState
  archetype: EncounterArchetype
  departmentId: string
  responsibleRole: StaffRole
  responsibleUserId?: string
  operationalMode: OperationalMode
  updatedAt: string
}

export interface EncounterDetail extends EncounterWorklistItem {
  version: number
  openedAt: string
  reason: string
  handoff?: EncounterHandoff | null
  discharge?: EncounterDischarge | null
  tasks: TaskSummary[]
  timeline: TimelineEvent[]
}

export interface CollectionResponse<T> {
  items: T[]
  refreshedAt?: string
}

export interface OpenEncounterInput {
  patientId: string
  archetype: EncounterArchetype
  openedAt: string
  reason: string
  actorContext: ActorContext
}

export interface CheckInEncounterInput {
  expectedVersion: number
  checkedInAt: string
  reason: string
  actorContext: ActorContext
}

export interface StartAssessmentInput {
  expectedVersion: number
  startedAt: string
  reason: string
  actorContext: ActorContext
}

export interface StartConsultationInput {
  expectedVersion: number
  startedAt: string
  reason: string
  actorContext: ActorContext
}

export interface ActivateOrdersInput {
  expectedVersion: number
  activationReason: string
  initialOrderScope: string[]
  actorContext: ActorContext
}

export interface StartTreatmentInput {
  expectedVersion: number
  treatmentStartedAt: string
  reason: string
  actorContext: ActorContext
}
