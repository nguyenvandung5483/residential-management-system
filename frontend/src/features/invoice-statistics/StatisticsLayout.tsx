import { Suspense } from 'react'
import { NavLink, Outlet, Navigate, useLocation } from 'react-router'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import './statistics.css'

export function StatisticsLayout() {
  return <div className="statistics-page">
    <PageHeader title="Thống kê" description="Theo dõi quyên góp và tình hình thu phí của chung cư." />
    <nav className="statistics-nav" aria-label="Các phần thống kê">
      <NavLink to="/statistics/fees">▤　 Thống kê thu phí</NavLink>
      <NavLink to="/statistics/donations">♡　 Thống kê quyên góp</NavLink>
    </nav>
    <Suspense fallback={<PageState kind="loading" title="Đang tải thống kê…" />}><Outlet /></Suspense>
  </div>
}

export function StatisticsRedirect({ section }: { section: 'donations' | 'fees' }) {
  const { search, hash } = useLocation()
  return <Navigate replace to={`/statistics/${section}${search}${hash}`} />
}
