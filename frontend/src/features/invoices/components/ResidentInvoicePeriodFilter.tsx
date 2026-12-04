import { useEffect, useState } from 'react'
import { api } from '../../../lib/api'
import { SelectControl } from '../../../components/ui/SelectControl'
import { ActionButton } from '../../../components/ui/ActionButton'
import type { InvoicePage } from '../types'

/** Discover periods exclusively through the resident-scoped invoice API, never management APIs. */
export function ResidentInvoicePeriodFilter({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  const [periods, setPeriods] = useState<{ id: string; name: string }[]>([]), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('')
    async function load() {
      const found = new Map<string, string>()
      for (let page = 0; ; page++) {
        const result = await api<InvoicePage>(`/invoices?page=${page}&size=100&sort=issuedAt,desc`, { signal: controller.signal })
        for (const invoice of result.items) found.set(invoice.feePeriodId, invoice.feePeriodName)
        if (page + 1 >= result.totalPages) break
      }
      if (!controller.signal.aborted) setPeriods([...found].map(([id, name]) => ({ id, name })))
    }
    load().catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được bộ lọc đợt thu.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])
  return <div className="ui-field"><label htmlFor="my-invoice-period">Đợt thu</label>
    <SelectControl id="my-invoice-period" value={value} disabled={loading || !!error} onChange={event => onChange(event.target.value)}>
      <option value="">{loading ? 'Đang tải đợt thu…' : 'Tất cả đợt thu'}</option>
      {value && !periods.some(p => p.id === value) && <option value={value}>Đợt thu đã chọn</option>}
      {periods.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
    </SelectControl>
    {error && <div className="field-error" role="alert">{error} <ActionButton action="refresh" onClick={() => setAttempt(n => n + 1)}>Thử lại</ActionButton></div>}
  </div>
}
