import { apiRequest, buildCommandHeaders } from '@/lib/api/client.ts'
import type {
  ActivateOrdersInput,
  CheckInEncounterInput,
  CollectionResponse,
  CommandResult,
  EncounterDetail,
  EncounterState,
  EncounterWorklistItem,
  StartAssessmentInput,
  StartConsultationInput,
  StartTreatmentInput,
} from '@/lib/api/types.ts'

export function listEncounters(filters?: {
  state?: EncounterState | 'ALL'
  departmentId?: string
}) {
  return apiRequest<CollectionResponse<EncounterWorklistItem>>('/encounters/worklist', {
    query: {
      state: filters?.state && filters.state !== 'ALL' ? filters.state : undefined,
      departmentId: filters?.departmentId,
    },
  })
}

export function getEncounterDetail(encounterId: string) {
  return apiRequest<EncounterDetail>(`/encounters/${encounterId}`)
}

export function checkInEncounter(encounterId: string, input: CheckInEncounterInput) {
  return apiRequest<CommandResult, CheckInEncounterInput>(
    `/encounters/${encounterId}/check-in`,
    {
      method: 'POST',
      body: input,
      headers: buildCommandHeaders(input.expectedVersion),
    },
  )
}

export function startAssessment(
  encounterId: string,
  input: StartAssessmentInput,
) {
  return apiRequest<CommandResult, StartAssessmentInput>(
    `/encounters/${encounterId}/assessment/start`,
    {
      method: 'POST',
      body: input,
      headers: buildCommandHeaders(input.expectedVersion),
    },
  )
}

export function startConsultation(
  encounterId: string,
  input: StartConsultationInput,
) {
  return apiRequest<CommandResult, StartConsultationInput>(
    `/encounters/${encounterId}/consultation/start`,
    {
      method: 'POST',
      body: input,
      headers: buildCommandHeaders(input.expectedVersion),
    },
  )
}

export function activateOrders(
  encounterId: string,
  input: ActivateOrdersInput,
) {
  return apiRequest<CommandResult, ActivateOrdersInput>(
    `/encounters/${encounterId}/orders/activate`,
    {
      method: 'POST',
      body: input,
      headers: buildCommandHeaders(input.expectedVersion),
    },
  )
}

export function startTreatment(
  encounterId: string,
  input: StartTreatmentInput,
) {
  return apiRequest<CommandResult, StartTreatmentInput>(
    `/encounters/${encounterId}/treatment/start`,
    {
      method: 'POST',
      body: input,
      headers: buildCommandHeaders(input.expectedVersion),
    },
  )
}
