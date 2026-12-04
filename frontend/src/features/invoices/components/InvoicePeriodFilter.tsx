import { useEffect, useState } from 'react'
import { api } from '../../../lib/api'
import { SelectControl } from '../../../components/ui/SelectControl'
import { ActionButton } from '../../../components/ui/ActionButton'
import type { FeePeriod, FeePeriodPage } from '../../fees/types'

export function InvoicePeriodFilter({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  const [periods, setPeriods] = useState<FeePeriod[]>([]), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('')
    async function load() {
      const collected: FeePeriod[] = []
      for (let page = 0; ; page++) {
        const result = await api<FeePeriodPage>(`/fee-periods?page=${page}&size=100&sort=year,desc`, { signal: controller.signal })
        collected.push(...result.items)
        if (page + 1 >= result.totalPages) break
      }
      if (!controller.signal.aborted) setPeriods([...new Map(collected.map(p => [p.id, p])).values()])
    }
    load().catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được đợt thu.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])
  return <div className="ui-field"><label htmlFor="invoice-period">Đợt thu</label>
    <SelectControl id="invoice-period" value={value} disabled={loading || !!error} onChange={event => onChange(event.target.value)}>
      <option value="">{loading ? 'Đang tải đợt thu…' : 'Tất cả đợt thu'}</option>
      {value && !periods.some(p => p.id === value) && <option value={value}>Đợt thu #{value}</option>}
      {periods.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
    </SelectControl>
    {error && <div role="alert" className="field-error">{error} <ActionButton action="refresh" onClick={() => setAttempt(n => n + 1)}>Thử lại</ActionButton></div>}
  </div>
}
