import { useMemo } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell.tsx'
import { Panel } from '@/components/ui/Panel.tsx'
import { StatusBadge } from '@/components/ui/StatusBadge.tsx'
import {
  activateOrders,
  checkInEncounter,
  getEncounterDetail,
  startAssessment,
  startConsultation,
  startTreatment,
} from '@/lib/api/encounters.ts'
import type { CommandResult, EncounterDetail } from '@/lib/api/types.ts'
import { useEventStream } from '@/lib/hooks/useEventStream.ts'
import { useWorkstation } from '@/lib/hooks/useWorkstation.tsx'
import { formatDateTime } from '@/lib/utils/date.ts'

interface TransitionAction {
  key: string
  label: string
  run: (encounter: EncounterDetail) => Promise<CommandResult>
}

export default function EncounterDetailPage() {
  const { encounterId = '' } = useParams()
  const queryClient = useQueryClient()
  const { actor } = useWorkstation()

  const encounterQuery = useQuery({
    queryKey: ['encounter', encounterId],
    queryFn: () => getEncounterDetail(encounterId),
    enabled: Boolean(encounterId),
  })

  useEventStream({
    url: `/api/v1/encounters/${encounterId}/stream`,
    enabled: Boolean(encounterId),
    onMessage: () => {
      void queryClient.invalidateQueries({ queryKey: ['encounter', encounterId] })
    },
    onPoll: () => {
      void queryClient.invalidateQueries({ queryKey: ['encounter', encounterId] })
    },
  })

  const actions = useMemo<TransitionAction[]>(() => {
    if (!encounterQuery.data) {
      return []
    }

    const encounter = encounterQuery.data
    const shared = {
      expectedVersion: encounter.version,
      actorContext: actor,
    }

    switch (encounter.state) {
      case 'REGISTERED':
        return [
          {
            key: 'check-in',
            label: 'Check in patient',
            run: () =>
              checkInEncounter(encounter.id, {
                ...shared,
                checkedInAt: new Date().toISOString(),
                reason: 'Patient arrived',
              }),
          },
        ]
      case 'CHECKED_IN':
        return [
          {
            key: 'assessment',
            label: 'Start assessment',
            run: () =>
              startAssessment(encounter.id, {
                ...shared,
                startedAt: new Date().toISOString(),
                reason: 'Clinical assessment started',
              }),
          },
        ]
      case 'UNDER_ASSESSMENT':
        return [
          {
            key: 'consultation',
            label: 'Start consultation',
            run: () =>
              startConsultation(encounter.id, {
                ...shared,
                startedAt: new Date().toISOString(),
                reason: 'Consultation started',
              }),
          },
        ]
      case 'UNDER_CONSULTATION':
        return [
          {
            key: 'orders',
            label: 'Activate medication + lab orders',
            run: () =>
              activateOrders(encounter.id, {
                ...shared,
                activationReason: 'Treatment plan requires medication and labs',
                initialOrderScope: ['MEDICATION', 'LAB'],
              }),
          },
        ]
      case 'ORDERS_ACTIVE':
        return [
          {
            key: 'treatment',
            label: 'Start treatment',
            run: () =>
              startTreatment(encounter.id, {
                ...shared,
                treatmentStartedAt: new Date().toISOString(),
                reason: 'Treatment initiated',
              }),
          },
        ]
      default:
        return []
    }
  }, [actor, encounterQuery.data])

  const transitionMutation = useMutation({
    mutationFn: (action: TransitionAction) => {
      if (!encounterQuery.data) {
        throw new Error('Encounter detail has not loaded')
      }

      return action.run(encounterQuery.data)
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['encounter', encounterId] })
      void queryClient.invalidateQueries({ queryKey: ['encounters'] })
    },
  })

  if (encounterQuery.isLoading) {
    return (
      <AppShell
        title="Encounter detail"
        subtitle="Loading the active encounter snapshot."
      >
        <div className="route-shell">Loading encounter detail...</div>
      </AppShell>
    )
  }

  if (!encounterQuery.data) {
    return (
      <AppShell
        title="Encounter detail"
        subtitle="Encounter detail is unavailable."
      >
        <div className="route-shell">
          <p>The encounter could not be loaded.</p>
          <Link className="button-secondary" to="/encounters">
            Back to encounter board
          </Link>
        </div>
      </AppShell>
    )
  }

  const encounter = encounterQuery.data

  return (
    <AppShell
      title={`Encounter ${encounter.patientHospitalNumber}`}
      subtitle="Projection snapshot for the current encounter state, actor lane, and timeline."
    >
      <div className="page-grid">
        <Panel
          title="Encounter snapshot"
          description="Commands are explicit and versioned. UI actions map to the documented phase-1 transition endpoints."
        >
          <div className="detail-grid">
            <div>
              <span className="section-label">Patient</span>
              <h3>{encounter.patientName}</h3>
              <p>{encounter.patientHospitalNumber}</p>
            </div>
            <div className="status-cluster">
              <StatusBadge tone="neutral">{encounter.state}</StatusBadge>
              <StatusBadge tone="warning">{encounter.operationalMode}</StatusBadge>
            </div>
            <p className="meta-row">Archetype: {encounter.archetype}</p>
            <p className="meta-row">Reason: {encounter.reason}</p>
            <p className="meta-row">Version: {encounter.version}</p>
            <p className="meta-row">Opened: {formatDateTime(encounter.openedAt)}</p>
          </div>
        </Panel>

        <Panel
          title="Next transition"
          description="Only the valid next state action is exposed in phase 1."
        >
          {actions.length ? (
            <div className="action-grid">
              {actions.map((action) => (
                <button
                  key={action.key}
                  className="button-primary"
                  type="button"
                  onClick={() => transitionMutation.mutate(action)}
                >
                  {action.label}
                </button>
              ))}
            </div>
          ) : (
            <p>No phase-1 transition is available from this state.</p>
          )}

          {transitionMutation.data ? (
            <div className="command-result">
              <StatusBadge
                tone={
                  transitionMutation.data.outcome === 'APPLIED'
                    ? 'success'
                    : 'warning'
                }
              >
                {transitionMutation.data.outcome}
              </StatusBadge>
              <p>Audit reference: {transitionMutation.data.auditReference}</p>
            </div>
          ) : null}
        </Panel>

        <Panel
          title="Timeline"
          description="Compact event chronology for the current encounter snapshot."
        >
          <ol className="timeline-list">
            {encounter.timeline.map((event) => (
              <li key={event.id}>
                <div>
                  <strong>{event.label}</strong>
                  <p>{event.description}</p>
                </div>
                <span>{formatDateTime(event.at)}</span>
              </li>
            ))}
          </ol>
        </Panel>
      </div>
    </AppShell>
  )
}
