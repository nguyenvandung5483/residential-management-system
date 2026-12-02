import type { ReactNode } from 'react'

type Props = { label: string; value: string; description?: string; icon: ReactNode; tone?: 'primary' | 'success' | 'neutral' | 'warning' | 'danger' }

export function StatCard({ label, value, description, icon, tone = 'primary' }: Props) {
  return <article className={`ui-stat-card ui-stat-card--${tone}`}>
    <span className="ui-stat-card-icon" aria-hidden="true">{icon}</span>
    <div><h3>{label}</h3><p className="ui-stat-card-value">{value}</p>
      {description && <p className="ui-stat-card-description">{description}</p>}
    </div>
  </article>
}
