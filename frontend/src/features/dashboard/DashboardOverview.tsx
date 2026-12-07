import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { AppIcon, type IconName } from '../../components/ui/AppIcon'
import { PageState } from '../../components/ui/PageState'
import { api } from '../../lib/api'
import { formatMoney } from '../../lib/format'
import type { InvoiceStatistics } from '../invoice-statistics/types'
import { monthlyTotals } from './monthlyTotals'
import './overview.css'

type Resources = { apartments: { total: number; occupied: number; vacant: number }; invoices: InvoiceStatistics; requests: { PENDING: number }; periods: { notStarted: number } }
type Data = { [K in keyof Resources]?: Resources[K] }

export function DashboardOverview({ fullName }: { fullName: string }) {
  const [data, setData] = useState<Data>({})
  const [errors, setErrors] = useState<Partial<Record<keyof Resources, string>>>({})
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setData({}); setErrors({})
    async function fetchResource<K extends keyof Resources>(key: K, url: string) {
      try {
        const result = await api<Resources[K]>(url, { signal: controller.signal })
        if (!controller.signal.aborted) setData(current => ({ ...current, [key]: result }))
      } catch (cause) {
        if (!controller.signal.aborted) setErrors(current => ({ ...current, [key]: cause instanceof Error ? cause.message : 'Không tải được dữ liệu.' }))
      }
    }
    void Promise.allSettled([fetchResource('apartments', '/apartments/statistics'), fetchResource('invoices', '/invoice-statistics'), fetchResource('requests', '/residence-requests/statistics'), fetchResource('periods', '/fee-periods/statistics')])
    return () => controller.abort()
  }, [attempt])
  const totals = data.invoices ? monthlyTotals(data.invoices) : null
  const month = data.invoices?.asOfDate.slice(0, 7).split('-').reverse().join('/')
  const occupancy = data.apartments?.total ? Math.round(data.apartments.occupied / data.apartments.total * 100) : 0
  const today = new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', weekday: 'long', day: '2-digit', month: '2-digit', year: 'numeric' }).format(new Date())
  const tasks: { key: keyof Resources; value: number | undefined; label: string; icon: IconName; to: string; action: string }[] = [
    { key: 'requests', value: data.requests?.PENDING, label: 'Yêu cầu cư dân chờ duyệt', icon: 'requests', to: '/residence-requests?status=PENDING', action: 'Duyệt ngay' },
    { key: 'invoices', value: data.invoices?.totals.overdueCount, label: 'Hóa đơn quá hạn', icon: 'invoice', to: '/invoices?status=UNPAID&overdue=true', action: 'Xem hóa đơn' },
    { key: 'periods', value: data.periods?.notStarted, label: 'Đợt thu phí chưa bắt đầu', icon: 'calendar', to: '/fee-periods?state=NOT_STARTED', action: 'Xem đợt thu' },
  ]
  function state(key: keyof Resources) {
    return errors[key] ? <PageState kind="error" title="Chưa tải được dữ liệu" description={errors[key]} onRetry={() => setAttempt(n => n + 1)} /> : <PageState kind="loading" title="Đang tải…" />
  }
  return <div className="overview-dashboard">
    <p className="overview-greeting">Xin chào {fullName} · {today}</p>
    <section aria-labelledby="overview-tasks-title"><h2 id="overview-tasks-title" className="overview-section-title">Cần xử lý hôm nay</h2>
      <div className="overview-tasks">{tasks.map(task => <Link key={task.key} to={task.to} className={`overview-task ${task.value && task.value > 0 ? 'overview-task--attention' : ''}`}>
        <span className="overview-task-icon"><AppIcon name={task.icon} /></span>
        <span className="overview-task-copy"><strong>{errors[task.key] ? '—' : task.value?.toLocaleString('vi-VN') ?? '…'}</strong><span>{task.label}</span>{errors[task.key] && <small>Chưa tải được dữ liệu</small>}</span>
        {!!task.value && <span className="overview-task-action">{task.action} <AppIcon name="next" /></span>}
      </Link>)}</div>
    </section>
    <div className="overview-panels">
      <section className="overview-panel" aria-labelledby="overview-fees-title">
        <div className="overview-panel-heading"><h2 id="overview-fees-title">Tình hình thu phí</h2>{month && <span className="overview-month"><AppIcon name="calendar" /> Tháng {month}</span>}</div>
        {!totals ? state('invoices') : <>
          <div className="overview-fee-total"><div><p>Tổng số tiền phải thu · {totals.invoiceCount.toLocaleString('vi-VN')} hóa đơn</p><strong>{formatMoney(totals.totalAmount)}</strong></div><div className="overview-rate"><p>Tỷ lệ đã thu</p><strong>{totals.collectionRate.replace(/\.00$/, '').replace('.', ',')}%</strong></div></div>
          <div className="overview-progress overview-progress--fees" role="progressbar" aria-label="Tỷ lệ đã thu tháng hiện tại" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Number(totals.collectionRate)}><span style={{ width: `${Math.min(100, Math.max(0, Number(totals.collectionRate)))}%` }} /></div>
          <div className="overview-legend"><span><i />Đã thu</span><span><i />Còn lại</span></div>
          <div className="overview-money-cards">{[
            { label: 'Đã thu', amount: totals.paidAmount, count: totals.paidCount, tone: 'paid' },
            { label: 'Chưa thu', amount: totals.unpaidAmount, count: totals.unpaidCount, tone: 'unpaid' },
            { label: 'Quá hạn', amount: totals.overdueAmount, count: totals.overdueCount, tone: 'overdue' },
          ].map(item => <div className={`overview-money overview-money--${item.tone}`} key={item.tone}><span>{item.label}</span><strong>{formatMoney(item.amount)}</strong><small>{item.count.toLocaleString('vi-VN')} hóa đơn</small></div>)}</div>
          {totals.invoiceCount === 0 && <p className="overview-empty">Tháng này chưa có hóa đơn.</p>}
          <p className="overview-fees-caption">Các đợt thu thuộc tháng {month}.</p>
        </>}
      </section>
      <section className="overview-panel overview-apartments" aria-labelledby="overview-apartments-title">
        <div className="overview-panel-heading"><h2 id="overview-apartments-title">Tình trạng căn hộ</h2></div>
        {!data.apartments ? state('apartments') : <>
          <p className="overview-apartment-total"><strong>{data.apartments.total.toLocaleString('vi-VN')}</strong> căn hộ</p>
          <div className="overview-progress overview-progress--apartments" role="progressbar" aria-label="Tỷ lệ căn hộ có cư dân" aria-valuemin={0} aria-valuemax={100} aria-valuenow={occupancy}><span style={{ width: `${occupancy}%` }} /></div>
          <p className="overview-occupancy">Lấp đầy {occupancy}% ({data.apartments.occupied}/{data.apartments.total} căn)</p>
          <dl className="overview-apartment-details"><div><dt><i />Đang có hộ cư trú</dt><dd>{data.apartments.occupied.toLocaleString('vi-VN')}</dd></div><div><dt><i />Căn hộ trống</dt><dd>{data.apartments.vacant.toLocaleString('vi-VN')}</dd></div></dl>
          <Link className="overview-detail-link" to="/apartments">Xem danh sách căn hộ <AppIcon name="next" /></Link>
        </>}
      </section>
    </div>
  </div>
}
