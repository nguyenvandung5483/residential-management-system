import { Button } from './Button'

type Props = { page: number; pageSize: number; total: number; onPageChange: (page: number) => void; disabled?: boolean }

export function Pagination({ page, pageSize, total, onPageChange, disabled }: Props) {
  const count = Math.max(0, Number.isFinite(total) ? Math.trunc(total) : 0)
  const size = Math.max(1, Number.isFinite(pageSize) ? Math.trunc(pageSize) : 1)
  const pages = Math.max(1, Math.ceil(count / size))
  const current = Math.min(pages, Math.max(1, Number.isFinite(page) ? Math.trunc(page) : 1))
  return <nav className="ui-pagination" aria-label="Phân trang">
    <span aria-live="polite">{count ? `${(current - 1) * size + 1}–${Math.min(current * size, count)} / ${count} bản ghi` : '0 bản ghi'}</span>
    <div><Button variant="secondary" disabled={disabled || current === 1} onClick={() => onPageChange(current - 1)} aria-label="Trang trước">Trước</Button>
      <span>Trang {current} / {pages}</span>
      <Button variant="secondary" disabled={disabled || current === pages} onClick={() => onPageChange(current + 1)} aria-label="Trang sau">Sau</Button></div>
  </nav>
}
