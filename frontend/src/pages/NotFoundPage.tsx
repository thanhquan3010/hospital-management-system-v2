import { Link } from 'react-router-dom'
import { AppShell } from '@/components/layout/AppShell.tsx'

export default function NotFoundPage() {
  return (
    <AppShell
      title="Route not found"
      subtitle="The requested screen is outside the phase-1 workspace."
    >
      <div className="route-shell">
        <p>Pick an active workflow to continue.</p>
        <Link className="button-primary" to="/dashboard">
          Return to dashboard
        </Link>
      </div>
    </AppShell>
  )
}
