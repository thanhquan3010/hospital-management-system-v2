import { apiRequest, buildCommandHeaders } from '@/lib/api/client.ts'
import type {
  CollectionResponse,
  CommandResult,
  OpenEncounterInput,
  PatientSummary,
  RegisterPatientInput,
} from '@/lib/api/types.ts'

export function searchPatients(query: string) {
  return apiRequest<CollectionResponse<PatientSummary>>('/patients/search', {
    query: {
      query,
    },
  })
}

export function registerPatient(input: RegisterPatientInput) {
  return apiRequest<PatientSummary, RegisterPatientInput>('/patients/register', {
    method: 'POST',
    body: input,
    headers: buildCommandHeaders(),
  })
}

export function openEncounter(input: OpenEncounterInput) {
  return apiRequest<CommandResult, OpenEncounterInput>('/encounters', {
    method: 'POST',
    body: input,
    headers: buildCommandHeaders(),
  })
}
