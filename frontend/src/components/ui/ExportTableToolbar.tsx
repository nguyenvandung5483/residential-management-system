import type { ReactNode } from 'react'
import './excel-export.css'

export function ExportTableToolbar({ count, countLabel = 'bản ghi', children }: { count?: number; countLabel?: string; children: ReactNode }) {
  return <div className="excel-export-toolbar">
    <span className="ui-list-count" aria-live="polite">{count === undefined ? '—' : count.toLocaleString('vi-VN')} {countLabel}</span>
    {children}
  </div>
}
