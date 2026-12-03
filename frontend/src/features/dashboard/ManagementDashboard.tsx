import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { StatCard } from '../../components/ui/StatCard'
import { api } from '../../lib/api'
import { AppIcon } from '../../components/ui/AppIcon'
import './dashboard.css'

type Statistics = { total: number; occupied: number; vacant: number }

const shortcuts = [
  { to: '/apartments', title: 'Căn hộ', description: 'Tra cứu căn hộ và tình trạng cư trú.', icon: 'building' },
  { to: '/households', title: 'Hộ gia đình', description: 'Xem hồ sơ hộ và tiếp nhận hộ mới.', icon: 'house' },
  { to: '/residents', title: 'Nhân khẩu', description: 'Tra cứu nhân khẩu và lịch sử cư trú.', icon: 'people' },
  { to: '/residence-requests', title: 'Yêu cầu nhân khẩu', description: 'Xem và xử lý đề nghị của cư dân.', icon: 'requests' },
  { to: '/residence-registrations', title: 'Đăng ký cư trú', description: 'Quản lý thường trú, tạm trú và tạm vắng.', icon: 'registrations' },
  { to: '/residence-events', title: 'Biến động cư trú', description: 'Tra cứu nhật ký biến động toàn khu.', icon: 'history' },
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
        <Link to="/apartments">Xem danh sách <AppIcon name="next" /></Link>
      </div>
      {loading ? <div className="panel"><PageState kind="loading" title="Đang tải thống kê căn hộ…" /></div>
        : error ? <div className="panel"><PageState kind="error" title="Chưa tải được thống kê" description={error} onRetry={() => setAttempt(value => value + 1)} /></div>
          : statistics && <>
            <div className="dashboard-stat-cards">
              <StatCard label="Tổng căn hộ" value={statistics.total.toLocaleString('vi-VN')} description="Toàn bộ căn hộ trong tòa nhà" icon={<AppIcon name="building" />} />
              <StatCard label="Đang có hộ cư trú" value={statistics.occupied.toLocaleString('vi-VN')} description="Căn hộ có hộ đang ở" tone="success" icon={<AppIcon name="people" />} />
              <StatCard label="Căn hộ trống" value={statistics.vacant.toLocaleString('vi-VN')} description="Căn hộ chưa có hộ đang ở" tone="neutral" icon={<AppIcon name="vacant" />} />
            </div>
            {statistics.total === 0 && <PageState kind="empty" title="Chưa có căn hộ" description="Mở danh sách căn hộ để thêm căn hộ đầu tiên." />}
          </>}
    </section>

    <section aria-labelledby="dashboard-shortcuts-title">
      <div className="dashboard-section-heading"><h2 id="dashboard-shortcuts-title">Truy cập nhanh</h2></div>
      <div className="dashboard-shortcuts">{shortcuts.map(item => <Link key={item.to} to={item.to} className="dashboard-shortcut">
        <span className="dashboard-shortcut-icon"><AppIcon name={item.icon} /></span>
        <span className="dashboard-shortcut-copy"><strong>{item.title}</strong><span>{item.description}</span></span>
        <AppIcon className="dashboard-shortcut-arrow" name="next" />
      </Link>)}</div>
    </section>
  </div>
}
