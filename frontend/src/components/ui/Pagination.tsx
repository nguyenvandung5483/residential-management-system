import { Button } from './Button'
import { AppIcon } from './AppIcon'
import type { ReactNode } from 'react'

type Props = { page: number; pageSize: number; total?: number; onPageChange: (page: number) => void; disabled?: boolean; sizeControl?: ReactNode; hasNext?: boolean; itemCount?: number }

export function Pagination({ page, pageSize, total, onPageChange, disabled, sizeControl, hasNext = false, itemCount = 0 }: Props) {
  const knownTotal = typeof total === 'number' && Number.isFinite(total)
  const count = Math.max(0, knownTotal ? Math.trunc(total) : 0)
  const size = Math.max(1, Number.isFinite(pageSize) ? Math.trunc(pageSize) : 1)
  const pages = Math.max(1, Math.ceil(count / size))
  const requested = Math.max(1, Number.isFinite(page) ? Math.trunc(page) : 1)
  const current = knownTotal ? Math.min(pages, requested) : requested
  const visibleCount = knownTotal ? Math.min(size, Math.max(0, count - (current - 1) * size)) : Math.min(size, Math.max(0, itemCount))
  const range = visibleCount ? `${(current - 1) * size + 1}–${(current - 1) * size + visibleCount}` : '0'
  return <nav className="ui-pagination" aria-label="Phân trang">
    <span aria-live="polite">{knownTotal && count ? `${range} / ${count} bản ghi` : `${range} bản ghi`}</span>
    <div>{sizeControl}<Button variant="secondary" disabled={disabled || current === 1} onClick={() => onPageChange(current - 1)} aria-label="Trang trước"><AppIcon name="chevronLeft" />Trước</Button>
      <span>Trang {current}{knownTotal && ` / ${pages}`}</span>
      <Button variant="secondary" disabled={disabled || (knownTotal ? current === pages : !hasNext)} onClick={() => onPageChange(current + 1)} aria-label="Trang sau">Sau<AppIcon name="chevronRight" /></Button></div>
  </nav>
}
