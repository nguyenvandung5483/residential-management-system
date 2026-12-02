import type { ReactNode } from 'react'

type Props = { title: string; description?: string; eyebrow?: string; actions?: ReactNode }

export function PageHeader({ title, description, eyebrow, actions }: Props) {
  return <header className="ui-page-header">
    <div className="ui-page-header-copy">
      {eyebrow && <p className="ui-page-header-eyebrow">{eyebrow}</p>}
      <h1>{title}</h1>
      {description && <p className="ui-page-header-description">{description}</p>}
    </div>
    {actions && <div className="ui-page-header-actions">{actions}</div>}
  </header>
}
