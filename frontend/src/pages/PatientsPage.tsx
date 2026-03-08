import { useMemo, useState } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { AppShell } from '@/components/layout/AppShell.tsx'
import { Panel } from '@/components/ui/Panel.tsx'
import { StatusBadge } from '@/components/ui/StatusBadge.tsx'
import { openEncounter, registerPatient, searchPatients } from '@/lib/api/patients.ts'
import type {
  EncounterArchetype,
  PatientSummary,
  RegisterPatientInput,
} from '@/lib/api/types.ts'
import { useWorkstation } from '@/lib/hooks/useWorkstation.tsx'

const patientSchema = z.object({
  hospitalNumber: z.string().min(3, 'Hospital number is required'),
  fullName: z.string().min(3, 'Full name is required'),
  dateOfBirth: z.string().min(1, 'Date of birth is required'),
  gender: z.enum(['MALE', 'FEMALE', 'OTHER']),
  primaryIdentifier: z.string().min(4, 'Primary identifier is required'),
})

type PatientFormValues = z.infer<typeof patientSchema>

const encounterDefaults = {
  archetype: 'EMERGENCY_VISIT' as EncounterArchetype,
  reason: 'ER intake',
}

function patientKey(patient: PatientSummary) {
  return `${patient.hospitalNumber}-${patient.primaryIdentifier}`
}

export default function PatientsPage() {
  const navigate = useNavigate()
  const { actor } = useWorkstation()
  const [searchTerm, setSearchTerm] = useState('Nguyen')
  const [encounterDrafts, setEncounterDrafts] = useState<
    Record<string, typeof encounterDefaults>
  >({})

  const patientQuery = useQuery({
    queryKey: ['patients', searchTerm],
    queryFn: () => searchPatients(searchTerm),
    enabled: searchTerm.trim().length > 1,
  })

  const registerForm = useForm<PatientFormValues>({
    resolver: zodResolver(patientSchema),
    defaultValues: {
      hospitalNumber: '',
      fullName: '',
      dateOfBirth: '',
      gender: 'MALE',
      primaryIdentifier: '',
    },
  })

  const registerPatientMutation = useMutation({
    mutationFn: (input: RegisterPatientInput) => registerPatient(input),
    onSuccess: () => {
      registerForm.reset()
      void patientQuery.refetch()
    },
  })

  const openEncounterMutation = useMutation({
    mutationFn: ({
      patientId,
      archetype,
      reason,
    }: {
      patientId: string
      archetype: EncounterArchetype
      reason: string
    }) =>
      openEncounter({
        patientId,
        archetype,
        openedAt: new Date().toISOString(),
        reason,
        actorContext: actor,
      }),
    onSuccess: (result) => {
      navigate(`/encounters/${result.encounterId}`)
    },
  })

  const results = useMemo(
    () => patientQuery.data?.items ?? [],
    [patientQuery.data?.items],
  )

  const updateEncounterDraft = (
    patientId: string,
    partial: Partial<typeof encounterDefaults>,
  ) => {
    setEncounterDrafts((current) => ({
      ...current,
      [patientId]: {
        ...(current[patientId] ?? encounterDefaults),
        ...partial,
      },
    }))
  }

  return (
    <AppShell
      title="Patients"
      subtitle="Search the master patient index, register a patient, and open a new encounter."
    >
      <div className="page-grid">
        <Panel
          title="Patient search"
          description="Bound search input keeps the worklist cheap for the backend and responsive for the user."
        >
          <label className="field-stack" htmlFor="patient-search">
            Search by name, hospital number, or identifier
            <input
              id="patient-search"
              value={searchTerm}
              onChange={(event) => setSearchTerm(event.target.value)}
              placeholder="Search patients"
            />
          </label>
          <div className="card-stack">
            {results.map((patient) => {
              const draft = encounterDrafts[patient.id] ?? encounterDefaults

              return (
                <article key={patientKey(patient)} className="data-card">
                  <div className="data-card-header">
                    <div>
                      <h4>{patient.fullName}</h4>
                      <p>
                        {patient.hospitalNumber} · {patient.primaryIdentifier}
                      </p>
                    </div>
                    <StatusBadge tone="neutral">{patient.gender}</StatusBadge>
                  </div>
                  <p className="meta-row">DOB: {patient.dateOfBirth}</p>
                  <div className="inline-form">
                    <select
                      aria-label={`Archetype for ${patient.fullName}`}
                      value={draft.archetype}
                      onChange={(event) =>
                        updateEncounterDraft(patient.id, {
                          archetype: event.target.value as EncounterArchetype,
                        })
                      }
                    >
                      <option value="EMERGENCY_VISIT">Emergency visit</option>
                      <option value="OUTPATIENT_CONSULTATION">
                        Outpatient consultation
                      </option>
                      <option value="INPATIENT_ADMISSION">
                        Inpatient admission
                      </option>
                    </select>
                    <input
                      aria-label={`Reason for ${patient.fullName}`}
                      value={draft.reason}
                      onChange={(event) =>
                        updateEncounterDraft(patient.id, {
                          reason: event.target.value,
                        })
                      }
                    />
                    <button
                      className="button-primary"
                      type="button"
                      onClick={() =>
                        openEncounterMutation.mutate({
                          patientId: patient.id,
                          archetype: draft.archetype,
                          reason: draft.reason,
                        })
                      }
                    >
                      Open encounter
                    </button>
                  </div>
                </article>
              )
            })}
            {patientQuery.isLoading ? <p>Searching patient index...</p> : null}
            {!patientQuery.isLoading && results.length === 0 ? (
              <p>No patients match the current query.</p>
            ) : null}
          </div>
        </Panel>

        <Panel
          title="Register patient"
          description="Fast intake capture for reception and clinical roles with local validation before the API call."
        >
          <form
            className="form-grid"
            onSubmit={registerForm.handleSubmit((values) =>
              registerPatientMutation.mutate(values),
            )}
          >
            <label className="field-stack" htmlFor="hospitalNumber">
              Hospital number
              <input id="hospitalNumber" {...registerForm.register('hospitalNumber')} />
            </label>
            <label className="field-stack" htmlFor="fullName">
              Full name
              <input id="fullName" {...registerForm.register('fullName')} />
            </label>
            <label className="field-stack" htmlFor="dateOfBirth">
              Date of birth
              <input
                id="dateOfBirth"
                type="date"
                {...registerForm.register('dateOfBirth')}
              />
            </label>
            <label className="field-stack" htmlFor="gender">
              Gender
              <select id="gender" {...registerForm.register('gender')}>
                <option value="MALE">Male</option>
                <option value="FEMALE">Female</option>
                <option value="OTHER">Other</option>
              </select>
            </label>
            <label className="field-stack" htmlFor="primaryIdentifier">
              Primary identifier
              <input
                id="primaryIdentifier"
                {...registerForm.register('primaryIdentifier')}
              />
            </label>
            <div className="form-actions">
              <button className="button-primary" type="submit">
                Register patient
              </button>
              {registerPatientMutation.isSuccess ? (
                <StatusBadge tone="success">Registered</StatusBadge>
              ) : null}
            </div>
            {Object.values(registerForm.formState.errors).map((error) => (
              <p key={error.message} className="error-copy">
                {error.message}
              </p>
            ))}
          </form>
        </Panel>
      </div>
    </AppShell>
  )
}
