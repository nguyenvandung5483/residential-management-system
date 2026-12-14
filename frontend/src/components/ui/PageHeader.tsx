import type { ReactNode } from 'react'

type Props = { title: string; description?: string; eyebrow?: string; actions?: ReactNode }

export function PageHeader({ actions }: Props) {
  if (!actions) return null
  return <div className="ui-page-header ui-page-header--actions">
    <div className="ui-page-header-actions">{actions}</div>
  </div>
}
