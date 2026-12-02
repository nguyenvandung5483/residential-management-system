import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { StatCard } from '../../components/ui/StatCard'
import { api } from '../../lib/api'
import { ApartmentIcon } from '../apartments/components/ApartmentIcon'
import './dashboard.css'

type Statistics = { total: number; occupied: number; vacant: number }

const shortcuts = [
  { to: '/apartments', title: 'Căn hộ', description: 'Tra cứu căn hộ và tình trạng cư trú.', icon: 'building' },
  { to: '/households', title: 'Hộ gia đình', description: 'Xem hồ sơ hộ và tiếp nhận hộ mới.', icon: 'people' },
  { to: '/residents', title: 'Cư dân', description: 'Tra cứu nhân khẩu và lịch sử cư trú.', icon: 'people' },
  { to: '/residence-requests', title: 'Yêu cầu nhân khẩu', description: 'Xem và xử lý đề nghị của cư dân.', icon: 'history' },
] as const

export function ManagementDashboard({ fullName }: { fullName: string }) {
  const [statistics, setStatistics] = useState<Statistics | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setStatistics(null)
    setError('')
    api<Statistics>('/apartments/statistics', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setStatistics(result) })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê căn hộ.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  return <div className="management-dashboard">
    <section className="management-dashboard-welcome">
      <PageHeader eyebrow="BLUEMOON RESIDENCE" title="Tổng quan chung cư"
        description={`Xin chào, ${fullName}. Theo dõi tình trạng căn hộ và truy cập các công việc quản lý.`} />
      <div className="dashboard-building" aria-hidden="true">
        <svg viewBox="0 0 200 140" fill="none">
          <path d="M28 131V51l53-19v99M81 131V12l79 23v96M160 131V69l24 10v52" stroke="currentColor" strokeWidth="3" strokeLinejoin="round" />
          <path d="M95 35v8m18-3v8m18-3v8m14-3v8M95 60v8m18-3v8m18-3v8m14-3v8M95 85v8m18-3v8m18-3v8m14-3v8M43 65v8m21-15v8M43 90v8m21-15v8M8 132h184M109 131v-17h24v17" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
        </svg>
      </div>
    </section>

    <section aria-labelledby="dashboard-statistics-title">
      <div className="dashboard-section-heading"><h2 id="dashboard-statistics-title">Tình trạng căn hộ</h2>
        <Link to="/apartments">Xem danh sách <span aria-hidden="true">→</span></Link>
      </div>
      {loading ? <div className="panel"><PageState kind="loading" title="Đang tải thống kê căn hộ…" /></div>
        : error ? <div className="panel"><PageState kind="error" title="Chưa tải được thống kê" description={error} onRetry={() => setAttempt(value => value + 1)} /></div>
          : statistics && <>
            <div className="dashboard-stat-cards">
              <StatCard label="Tổng căn hộ" value={statistics.total.toLocaleString('vi-VN')} description="Toàn bộ căn hộ trong tòa nhà" icon={<ApartmentIcon name="building" />} />
              <StatCard label="Đang có hộ cư trú" value={statistics.occupied.toLocaleString('vi-VN')} description="Căn hộ có hộ đang ở" tone="success" icon={<ApartmentIcon name="people" />} />
              <StatCard label="Căn hộ trống" value={statistics.vacant.toLocaleString('vi-VN')} description="Căn hộ chưa có hộ đang ở" tone="neutral" icon={<ApartmentIcon name="door" />} />
            </div>
            {statistics.total === 0 && <PageState kind="empty" title="Chưa có căn hộ" description="Mở danh sách căn hộ để thêm căn hộ đầu tiên." />}
          </>}
    </section>

    <section aria-labelledby="dashboard-shortcuts-title">
      <div className="dashboard-section-heading"><h2 id="dashboard-shortcuts-title">Truy cập nhanh</h2></div>
      <div className="dashboard-shortcuts">{shortcuts.map(item => <Link key={item.to} to={item.to} className="dashboard-shortcut">
        <span className="dashboard-shortcut-icon"><ApartmentIcon name={item.icon} /></span>
        <span className="dashboard-shortcut-copy"><strong>{item.title}</strong><span>{item.description}</span></span>
        <span className="dashboard-shortcut-arrow" aria-hidden="true">→</span>
      </Link>)}</div>
    </section>
  </div>
}
