import { AppIcon } from './AppIcon'
import type { ComponentProps, ReactNode } from 'react'
import { Input } from './Input'
import './list-page.css'
import { ExportTableToolbar } from './ExportTableToolbar'

export function ListPageLayout({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <div className={`ui-list-page ${className}`}>{children}</div>
}

export function StatCardGroup({ children, label, className = '' }: { children: ReactNode; label: string; className?: string }) {
  return <section className={`ui-stat-group ${className}`} aria-label={label}>{children}</section>
}

export function DataTableCard({ children, title, count, countLabel = 'bản ghi', toolbar, headingIcon, headingActions, exportAction, className = '' }: {
  children: ReactNode; title: string; count?: number; countLabel?: string; toolbar?: ReactNode; headingIcon?: ReactNode; headingActions?: ReactNode; exportAction?: ReactNode; className?: string
}) {
  return <section className={`panel ui-data-card ${className}`} aria-label={title}>
    <div className="ui-data-card-heading"><h2>{headingIcon}{title}</h2>
      {!exportAction && (headingActions ? <div className="ui-data-card-heading-actions">
        {count !== undefined && <span className="ui-list-count" aria-live="polite">{count.toLocaleString('vi-VN')} {countLabel}</span>}
        {headingActions}
      </div> : count !== undefined && <span className="ui-list-count" aria-live="polite">{count.toLocaleString('vi-VN')} {countLabel}</span>)}
    </div>
    {toolbar}
    {exportAction && <ExportTableToolbar count={count} countLabel={countLabel}>{exportAction}</ExportTableToolbar>}
    {children}
  </section>
}

export function FilterBar({ children, className = '', ...props }: ComponentProps<'form'>) {
  return <form {...props} className={`ui-filter-bar ${className}`}>{children}</form>
}

export function SearchInput(props: ComponentProps<typeof Input>) {
  return <Input {...props} fieldClassName={`ui-search-field ${props.fieldClassName || ''}`}
    endAdornment={<AppIcon name="search" className="ui-search-icon" />} />
}

export function RowActions({ children }: { children: ReactNode }) {
  return <div className="ui-row-actions">{children}</div>
}
