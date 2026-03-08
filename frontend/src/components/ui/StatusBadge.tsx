import type { ReactNode } from 'react'

export function StatusBadge({
  tone,
  children,
}: {
  tone: 'neutral' | 'success' | 'warning' | 'critical'
  children: ReactNode
}) {
  return <span className={`status-badge status-badge-${tone}`}>{children}</span>
}
