import { useMemo, useState } from 'react'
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
import type {
  CommandResult,
  EncounterDetail,
  HandoffUrgency,
  StaffRole,
} from '@/lib/api/types.ts'
import { useEventStream } from '@/lib/hooks/useEventStream.ts'
import { useWorkstation } from '@/lib/hooks/useWorkstation.tsx'
import { formatDateTime } from '@/lib/utils/date.ts'

interface TransitionAction {
  key: string
  label: string
  run: (encounter: EncounterDetail) => Promise<CommandResult>
}

interface HandoffDraft {
  targetRole: StaffRole | ''
  targetUserId: string
  targetDepartmentId: string
  urgency: HandoffUrgency | ''
  clinicalSummary: string
  openOrderIds: string
  pendingTaskIds: string
  blockers: string
  acceptComment: string
}

const EMPTY_HANDOFF_DRAFT: HandoffDraft = {
  targetRole: '',
  targetUserId: '',
  targetDepartmentId: '',
  urgency: '',
  clinicalSummary: '',
  openOrderIds: '',
  pendingTaskIds: '',
  blockers: '',
  acceptComment: '',
}

const HANDOFF_ROLE_OPTIONS: StaffRole[] = ['NURSE', 'DOCTOR']
const HANDOFF_URGENCY_OPTIONS: HandoffUrgency[] = ['ROUTINE', 'HIGH', 'CRITICAL']

function formatDraftList(values?: string[] | null) {
  return values?.join('\n') ?? ''
}

function buildHandoffDraft(encounter: EncounterDetail): HandoffDraft {
  const handoff = encounter.handoff

  if (!handoff) {
    return EMPTY_HANDOFF_DRAFT
  }

  return {
    targetRole: handoff.targetRole,
    targetUserId: handoff.targetUserId ?? '',
    targetDepartmentId: handoff.targetDepartmentId ?? '',
    urgency: handoff.urgency,
    clinicalSummary: handoff.clinicalSummary,
    openOrderIds: formatDraftList(handoff.openOrderIds),
    pendingTaskIds: formatDraftList(handoff.pendingTaskIds),
    blockers: formatDraftList(handoff.blockers),
    acceptComment: handoff.acceptComment ?? '',
  }
}

function HandoffWorkspace({ encounter }: { encounter: EncounterDetail }) {
  const [handoffDraft, setHandoffDraft] = useState<HandoffDraft>(() =>
    buildHandoffDraft(encounter),
  )

  const updateHandoffDraft = <K extends keyof HandoffDraft>(
    field: K,
    value: HandoffDraft[K],
  ) => {
    setHandoffDraft((current) => ({
      ...current,
      [field]: value,
    }))
  }

  return (
    <Panel
      title="Handoff workspace"
      description="Hydrated from the latest encounter projection. Local edits reset whenever a fresher encounter snapshot arrives."
    >
      {encounter.handoff ? (
        <div className="detail-grid">
          <div className="status-cluster">
            <StatusBadge tone="warning">{encounter.handoff.status}</StatusBadge>
            <StatusBadge tone="neutral">{encounter.handoff.urgency}</StatusBadge>
          </div>
          <p className="meta-row">Requested: {formatDateTime(encounter.handoff.requestedAt)}</p>
          <p className="meta-row">
            Timeout:{' '}
            {encounter.handoff.timeoutAt
              ? formatDateTime(encounter.handoff.timeoutAt)
              : 'No timeout'}
          </p>
          <p className="meta-row">
            Accepted:{' '}
            {encounter.handoff.acceptedAt
              ? formatDateTime(encounter.handoff.acceptedAt)
              : 'Awaiting acceptance'}
          </p>
        </div>
      ) : (
        <p>No handoff has been captured for this encounter yet.</p>
      )}

      <div className="field-stack">
        <label className="field-stack" htmlFor="handoff-target-role">
          <span className="section-label">Target role draft</span>
          <select
            id="handoff-target-role"
            value={handoffDraft.targetRole}
            onChange={(event) =>
              updateHandoffDraft('targetRole', event.target.value as StaffRole | '')
            }
          >
            <option value="">Select target role</option>
            {HANDOFF_ROLE_OPTIONS.map((role) => (
              <option key={role} value={role}>
                {role}
              </option>
            ))}
          </select>
        </label>

        <label className="field-stack" htmlFor="handoff-target-user">
          <span className="section-label">Target user draft</span>
          <input
            id="handoff-target-user"
            value={handoffDraft.targetUserId}
            onChange={(event) => updateHandoffDraft('targetUserId', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-target-department">
          <span className="section-label">Target department draft</span>
          <input
            id="handoff-target-department"
            value={handoffDraft.targetDepartmentId}
            onChange={(event) => updateHandoffDraft('targetDepartmentId', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-urgency">
          <span className="section-label">Urgency draft</span>
          <select
            id="handoff-urgency"
            value={handoffDraft.urgency}
            onChange={(event) =>
              updateHandoffDraft('urgency', event.target.value as HandoffUrgency | '')
            }
          >
            <option value="">Select urgency</option>
            {HANDOFF_URGENCY_OPTIONS.map((urgency) => (
              <option key={urgency} value={urgency}>
                {urgency}
              </option>
            ))}
          </select>
        </label>

        <label className="field-stack" htmlFor="handoff-clinical-summary">
          <span className="section-label">Clinical summary draft</span>
          <textarea
            id="handoff-clinical-summary"
            rows={4}
            value={handoffDraft.clinicalSummary}
            onChange={(event) => updateHandoffDraft('clinicalSummary', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-open-order-ids">
          <span className="section-label">Open order ids draft</span>
          <textarea
            id="handoff-open-order-ids"
            rows={3}
            value={handoffDraft.openOrderIds}
            onChange={(event) => updateHandoffDraft('openOrderIds', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-pending-task-ids">
          <span className="section-label">Pending task ids draft</span>
          <textarea
            id="handoff-pending-task-ids"
            rows={3}
            value={handoffDraft.pendingTaskIds}
            onChange={(event) => updateHandoffDraft('pendingTaskIds', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-blockers">
          <span className="section-label">Blockers draft</span>
          <textarea
            id="handoff-blockers"
            rows={3}
            value={handoffDraft.blockers}
            onChange={(event) => updateHandoffDraft('blockers', event.target.value)}
          />
        </label>

        <label className="field-stack" htmlFor="handoff-accept-comment">
          <span className="section-label">Accept comment draft</span>
          <textarea
            id="handoff-accept-comment"
            rows={3}
            value={handoffDraft.acceptComment}
            onChange={(event) => updateHandoffDraft('acceptComment', event.target.value)}
          />
        </label>
      </div>
    </Panel>
  )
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
  const encounterSnapshotKey = `${encounter.id}:${encounter.version}`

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

        <HandoffWorkspace key={encounterSnapshotKey} encounter={encounter} />

        <Panel
          title="Operational tasks"
          description="Projection-backed tasks attached to the current encounter."
        >
          {encounter.tasks.length ? (
            <ol className="timeline-list">
              {encounter.tasks.map((task) => (
                <li key={task.id}>
                  <div>
                    <strong>{task.title}</strong>
                    <p>{task.description}</p>
                    <p className="meta-row">
                      {task.type} · {task.status} · {task.priority}
                    </p>
                  </div>
                  <span>{formatDateTime(task.createdAt)}</span>
                </li>
              ))}
            </ol>
          ) : (
            <p>No active tasks are attached to this encounter.</p>
          )}
        </Panel>

        <Panel
          title="Next transition"
          description="Only the valid next state action is executable here while handoff submit wiring lands in the next batch."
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
