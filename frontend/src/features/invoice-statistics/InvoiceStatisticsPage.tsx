import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { api } from '../../lib/api'
import { AppIcon } from '../../components/ui/AppIcon'
import { ListPageLayout } from '../../components/ui/ListPageLayout'
import { Button } from '../../components/ui/Button'
import { PageState } from '../../components/ui/PageState'
import { Select } from '../../components/ui/Select'
import { summarizePeriods } from './overview'
import { InvoiceStatisticsCards } from './InvoiceStatisticsCards'
import { FeeCharts } from './FeeCharts'
import type { InvoiceStatistics } from './types'
import './invoice-statistics.css'

export function InvoiceStatisticsPage() {
  const [params, setParams] = useSearchParams(), navigate = useNavigate()
  const periodId = params.get('feePeriodId') || ''
  const [data, setData] = useState<InvoiceStatistics | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const requestedPeriod = data?.periods.find(period => period.feePeriodId === periodId)
  const today = new Date()
  const year = Number(params.get('year') || requestedPeriod?.year || today.getFullYear())
  const month = Number(params.get('month') || requestedPeriod?.month || today.getMonth() + 1)
  const [receiptCount, setReceiptCount] = useState<number | null>(null)
  const fromDate = `${year}-${String(month).padStart(2, '0')}-01`
  const toDate = `${year}-${String(month).padStart(2, '0')}-${new Date(year, month, 0).getDate()}`
  const receiptsUrl = `/receipts?receiptType=INVOICE&fromDate=${fromDate}&toDate=${toDate}`

  useEffect(() => {
    const controller = new AbortController(); setData(null); setLoading(true); setError('')
    api<InvoiceStatistics>('/invoice-statistics', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê hóa đơn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    const controller = new AbortController()
    setReceiptCount(null)
    api<{ totalElements: number }>(`/receipts?receiptType=INVOICE&fromDate=${fromDate}&toDate=${toDate}&size=1`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setReceiptCount(result.totalElements) })
      .catch(() => { /* The receipt list remains available if its count cannot load. */ })
    return () => controller.abort()
  }, [fromDate, toDate])

  function browse(filter: 'all' | 'paid' | 'unpaid' | 'overdue') {
    const query = new URLSearchParams(); if (periodId) query.set('feePeriodId', periodId)
    if (filter === 'paid') query.set('status', 'PAID')
    if (filter === 'unpaid' || filter === 'overdue') query.set('status', 'UNPAID')
    if (filter === 'overdue') query.set('overdue', 'true')
    navigate('/invoices' + (query.size ? '?' + query : ''))
  }

  const years = [...new Set([year, today.getFullYear(), ...(data?.periods.map(period => period.year) ?? [])])].sort((a, b) => b - a)
  const periods = data?.periods.filter(period => period.year === year && period.month === month) ?? []
  const selectedPeriods = periods.filter(period => !periodId || period.feePeriodId === periodId)
  const totals = summarizePeriods(selectedPeriods)
  function changeFilter(key: 'year' | 'month' | 'feePeriodId', value: string) {
    const next = new URLSearchParams(params)
    if (key !== 'feePeriodId') next.delete('feePeriodId')
    if (value) next.set(key, value); else next.delete(key)
    setParams(next)
  }

  return <ListPageLayout className="invoice-statistics-page">
    
    <section className="panel invoice-statistics-filter statistics-filters" aria-label="Lọc thống kê">
      <Select label="Năm" value={year} onChange={event => changeFilter('year', event.target.value)}>{years.map(value => <option key={value} value={value}>{value}</option>)}</Select>
      <Select label="Tháng" value={month} onChange={event => changeFilter('month', event.target.value)}>{Array.from({ length: 12 }, (_, index) => <option key={index + 1} value={index + 1}>Tháng {index + 1}</option>)}</Select>
      <Select label="Đợt thu" value={periodId} onChange={event => changeFilter('feePeriodId', event.target.value)}><option value="">Tất cả đợt thu trong tháng</option>{periods.map(period => <option key={period.feePeriodId} value={period.feePeriodId}>{period.name}</option>)}</Select>
      <Button type="button" variant="secondary" onClick={() => {
        const next = new URLSearchParams(params)
        next.delete('year'); next.delete('month'); next.delete('feePeriodId')
        setParams(next)
      }}><AppIcon name="clearFilters" />Đặt lại</Button>
    </section>
    {loading ? <PageState kind="loading" title="Đang tải thống kê…" /> : error ? <PageState kind="error" title="Không tải được thống kê" description={error} onRetry={() => setAttempt(n => n + 1)} /> : data && <>
      <InvoiceStatisticsCards totals={totals} onBrowse={browse} receiptCount={receiptCount} receiptsUrl={receiptsUrl} />
      <FeeCharts data={{ ...data, totals }} year={year} years={years} onYearChange={value => changeFilter('year', value)} />
    </>}

  </ListPageLayout>
}
