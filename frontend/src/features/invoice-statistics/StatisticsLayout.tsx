import { Suspense } from 'react'
import { NavLink, Outlet, Navigate, useLocation } from 'react-router'
import { AppIcon } from '../../components/ui/AppIcon'
import { PageState } from '../../components/ui/PageState'
import './statistics.css'

export function StatisticsLayout() {
  return <div className="statistics-page">

    <nav className="statistics-nav" aria-label="Các phần thống kê">
      <NavLink to="/statistics/fees"><AppIcon name="wallet" />Thu phí</NavLink>
      <NavLink to="/statistics/donations"><AppIcon name="contributions" />Quyên góp</NavLink>
      <NavLink to="/statistics/residency"><AppIcon name="residencyManagement" />Cư trú</NavLink>
    </nav>
    <Suspense fallback={<PageState kind="loading" title="Đang tải thống kê…" />}><Outlet /></Suspense>
  </div>
}

export function StatisticsRedirect({ section }: { section: 'donations' | 'fees' | 'residency' }) {
  const { search, hash } = useLocation()
  return <Navigate replace to={`/statistics/${section}${search}${hash}`} />
}
