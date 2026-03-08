import type { PropsWithChildren } from 'react'
import { NavLink } from 'react-router-dom'
import { useWorkstation } from '@/lib/hooks/useWorkstation.tsx'

const roleOptions = ['RECEPTIONIST', 'NURSE', 'DOCTOR'] as const

export function AppShell({
  title,
  subtitle,
  children,
}: PropsWithChildren<{ title: string; subtitle: string }>) {
  const { actor, setActor } = useWorkstation()

  return (
    <div className="app-shell">
      <aside className="app-sidebar">
        <div className="brand-block">
          <span className="brand-kicker">HMS V1</span>
          <h1>Safety Kernel Workspace</h1>
          <p>Encounter-first operations for reception, nursing, and doctors.</p>
        </div>
        <nav className="nav-stack">
          <NavLink to="/dashboard">Dashboard</NavLink>
          <NavLink to="/patients">Patients</NavLink>
          <NavLink to="/encounters">Encounter Board</NavLink>
        </nav>
        <div className="workstation-card">
          <span className="section-label">Active workstation</span>
          <label className="field-stack" htmlFor="actor-role">
            Role
            <select
              id="actor-role"
              value={actor.role}
              onChange={(event) =>
                setActor({
                  ...actor,
                  role: event.target.value as (typeof roleOptions)[number],
                })
              }
            >
              {roleOptions.map((role) => (
                <option key={role} value={role}>
                  {role}
                </option>
              ))}
            </select>
          </label>
          <label className="field-stack" htmlFor="actor-id">
            Actor ID
            <input
              id="actor-id"
              value={actor.actorId}
              onChange={(event) =>
                setActor({
                  ...actor,
                  actorId: event.target.value,
                })
              }
            />
          </label>
          <label className="field-stack" htmlFor="department-id">
            Department
            <input
              id="department-id"
              value={actor.departmentId}
              onChange={(event) =>
                setActor({
                  ...actor,
                  departmentId: event.target.value,
                })
              }
            />
          </label>
        </div>
      </aside>
      <main className="page-shell">
        <header className="page-header">
          <div>
            <span className="section-label">Phase 1 workflow</span>
            <h2>{title}</h2>
            <p>{subtitle}</p>
          </div>
        </header>
        {children}
      </main>
    </div>
  )
}
