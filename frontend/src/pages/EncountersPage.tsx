import { useCallback, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell.tsx'
import { Panel } from '@/components/ui/Panel.tsx'
import { StatusBadge } from '@/components/ui/StatusBadge.tsx'
import { listEncounters } from '@/lib/api/encounters.ts'
import type { EncounterState } from '@/lib/api/types.ts'
import { useEventStream } from '@/lib/hooks/useEventStream.ts'
import { useWorkstation } from '@/lib/hooks/useWorkstation.tsx'
import { formatDateTime } from '@/lib/utils/date.ts'

const stateOptions: Array<EncounterState | 'ALL'> = [
  'ALL',
  'REGISTERED',
  'CHECKED_IN',
  'UNDER_ASSESSMENT',
  'UNDER_CONSULTATION',
  'ORDERS_ACTIVE',
  'TREATMENT_IN_PROGRESS',
]

export default function EncountersPage() {
  const queryClient = useQueryClient()
  const { actor } = useWorkstation()
  const [state, setState] = useState<EncounterState | 'ALL'>('ALL')

  const invalidateBoard = useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['encounters'] })
  }, [queryClient])

  const encounterQuery = useQuery({
    queryKey: ['encounters', state, actor.departmentId],
    queryFn: () =>
      listEncounters({
        state,
        departmentId: actor.departmentId,
      }),
  })

  const { status } = useEventStream({
    url: '/api/v1/encounters/stream',
    onMessage: invalidateBoard,
    onPoll: invalidateBoard,
  })

  return (
    <AppShell
      title="Encounter board"
      subtitle="Projection-backed queue for intake and early clinical flow, refreshed through SSE with polling fallback."
    >
      <Panel
        title="Live queue"
        description="Keep the clinical board scoped by department and state to stay responsive under load."
      >
        <div className="toolbar">
          <label className="field-stack" htmlFor="state-filter">
            State
            <select
              id="state-filter"
              value={state}
              onChange={(event) =>
                setState(event.target.value as EncounterState | 'ALL')
              }
            >
              {stateOptions.map((option) => (
                <option key={option} value={option}>
                  {option}
                </option>
              ))}
            </select>
          </label>
          <StatusBadge tone={status === 'live' ? 'success' : 'warning'}>
            {status}
          </StatusBadge>
        </div>

        <div className="card-stack">
          {encounterQuery.data?.items.map((encounter) => (
            <article key={encounter.id} className="data-card">
              <div className="data-card-header">
                <div>
                  <h4>{encounter.patientName}</h4>
                  <p>
                    {encounter.patientHospitalNumber} · {encounter.departmentId}
                  </p>
                </div>
                <StatusBadge tone="neutral">{encounter.state}</StatusBadge>
              </div>
              <p className="meta-row">
                {encounter.archetype} · Updated {formatDateTime(encounter.updatedAt)}
              </p>
              <div className="card-actions">
                <span className="meta-row">
                  Responsible role: {encounter.responsibleRole}
                </span>
                <Link className="button-secondary" to={`/encounters/${encounter.id}`}>
                  Open detail
                </Link>
              </div>
            </article>
          ))}
          {encounterQuery.isLoading ? <p>Loading encounter board...</p> : null}
          {!encounterQuery.isLoading && !encounterQuery.data?.items.length ? (
            <p>No encounters match the current filter.</p>
          ) : null}
        </div>
      </Panel>
    </AppShell>
  )
}
