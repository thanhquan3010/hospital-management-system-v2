import { Link } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell.tsx'
import { Panel } from '@/components/ui/Panel.tsx'
import { StatusBadge } from '@/components/ui/StatusBadge.tsx'

const priorities = [
  {
    title: 'Patient registration and intake',
    body: 'Search and register patients, then open a new encounter with explicit actor context.',
    tone: 'success' as const,
  },
  {
    title: 'Encounter board and state progression',
    body: 'Track the active queue by role and push encounters through the first clinical states.',
    tone: 'warning' as const,
  },
  {
    title: 'Live update baseline',
    body: 'SSE first, polling fallback. No dashboard depends on heavyweight socket infrastructure.',
    tone: 'neutral' as const,
  },
]

export default function DashboardPage() {
  return (
    <AppShell
      title="Clinical command center"
      subtitle="Phase 1 focuses on intake, encounter progression, and fast worklist refresh."
    >
      <div className="panel-grid">
        <Panel
          title="Workflow surfaces"
          description="Use these routes to exercise the first vertical slice."
        >
          <div className="action-grid">
            <Link className="action-card" to="/patients">
              <span className="section-label">Patients</span>
              <strong>Search, register, and open encounters</strong>
            </Link>
            <Link className="action-card" to="/encounters">
              <span className="section-label">Encounter board</span>
              <strong>Track the queue and move encounters forward</strong>
            </Link>
          </div>
        </Panel>
        <Panel
          title="Performance posture"
          description="Optimized for projection-backed reads and bounded client fetches."
        >
          <ul className="priority-list">
            {priorities.map((priority) => (
              <li key={priority.title}>
                <div>
                  <strong>{priority.title}</strong>
                  <p>{priority.body}</p>
                </div>
                <StatusBadge tone={priority.tone}>Active</StatusBadge>
              </li>
            ))}
          </ul>
        </Panel>
      </div>
    </AppShell>
  )
}
