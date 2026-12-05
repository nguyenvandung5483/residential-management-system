import { AppIcon } from '../components/ui/AppIcon'
import { pageTitle } from './pageTitle'
import { lazy, Suspense, useEffect, useState } from 'react'
import { api } from '../lib/api'
import { LoginPage } from '../features/auth/pages/LoginPage'
import { ResetPasswordPage } from '../features/auth/pages/ResetPasswordPage'
import { Link, Navigate, Route, Routes, useLocation } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'
import { OwnHouseholdPage } from '../features/households/pages/OwnHouseholdPage'
import { MyRequestsPage } from '../features/residents/pages/MyRequestsPage'
import { AppLayout } from '../layouts/AppLayout'
import { DashboardPage } from '../features/dashboard/DashboardPage'
import { NewsPage } from '../features/dashboard/NewsPage'
import { NewsDetailPage } from '../features/dashboard/NewsDetailPage'
import { GuestRoute, ProtectedRoute } from './ProtectedRoute'
import { StatusPage, StatusRoute } from './StatusPage'
import { UiPreviewPage } from '../features/dev/UiPreviewPage'
import { ProfilePage } from '../features/profile/pages/ProfilePage'
import { InvoicesPage as SepayInvoicesPage } from '../features/billing/InvoicesPage'
import { DonationsPage } from '../features/billing/DonationsPage'
import { MyInvoicesPage as MySepayInvoicesPage } from '../features/billing/MyInvoicesPage'
import { UsersPage } from '../features/users/pages/UsersPage'
import { ApartmentsPage } from '../features/apartments/pages/ApartmentsPage'
import { ApartmentDetailPage } from '../features/apartments/pages/ApartmentDetailPage'
import { HouseholdsPage } from '../features/households/pages/HouseholdsPage'
import { HouseholdDetailPage } from '../features/households/pages/HouseholdDetailPage'
import { ResidentsPage } from '../features/residents/pages/ResidentsPage'
import { FeeTypesPage } from '../features/fees/pages/FeeTypesPage'
import { PageState } from '../components/ui/PageState'
import { ResidentDetailPage } from '../features/residents/pages/ResidentDetailPage'
import { ResidenceRequestsPage } from '../features/residents/pages/ResidenceRequestsPage'
import { ResidenceRegistrationsPage } from '../features/residents/pages/ResidenceRegistrationsPage'
import { ResidenceEventsPage } from '../features/residents/pages/ResidenceEventsPage'

const FeePeriodsPage = lazy(() => import('../features/fees/pages/FeePeriodsPage').then(module => ({ default: module.FeePeriodsPage })))
const FeePeriodDetailPage = lazy(() => import('../features/fees/pages/FeePeriodDetailPage').then(module => ({ default: module.FeePeriodDetailPage })))
const InvoicesPage = lazy(() => import('../features/invoices/pages/InvoicesPage').then(module => ({ default: module.InvoicesPage })))
const InvoiceDetailPage = lazy(() => import('../features/invoices/pages/InvoiceDetailPage').then(module => ({ default: module.InvoiceDetailPage })))
const MyInvoicesPage = lazy(() => import('../features/invoices/pages/MyInvoicesPage').then(module => ({ default: module.MyInvoicesPage })))
const MyInvoiceDetailPage = lazy(() => import('../features/invoices/pages/InvoiceDetailPage').then(module => ({ default: module.MyInvoiceDetailPage })))
const InvoiceStatisticsPage = lazy(() => import('../features/invoice-statistics/InvoiceStatisticsPage').then(module => ({ default: module.InvoiceStatisticsPage })))
const PaymentReconciliationPage = lazy(() => import('../features/invoice-statistics/PaymentReconciliationPage').then(module => ({ default: module.PaymentReconciliationPage })))
const ReceiptsPage = lazy(() => import('../features/receipts/pages/ReceiptsPage').then(module => ({ default: module.ReceiptsPage })))
const DonationCampaignsPage = lazy(() => import('../features/donations/DonationCampaignsPage').then(module => ({ default: module.DonationCampaignsPage })))

type Health = {
  status: string
  application: string
  database: string
}

export function App() {
  const location = useLocation()
  useEffect(() => {
    document.title = `${pageTitle(location.pathname, import.meta.env.DEV)} | BlueMoon`
    window.scrollTo(0, 0)
    const main = document.getElementById('main-content')
    main?.scrollTo(0, 0)
    main?.focus({ preventScroll: true })
  }, [location.pathname])
  return <Routes>
    <Route path="/" element={<FoundationPage />} />
    <Route path="/403" element={<StatusRoute code={403} />} />
    <Route element={<GuestRoute />}><Route path="/login" element={<LoginPage />} /><Route path="/reset-password" element={<ResetPasswordPage />} /></Route>
    <Route element={<ProtectedRoute />}>
      <Route element={<AppLayout />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/news" element={<NewsPage />} />
        <Route path="/news/:id" element={<NewsDetailPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF', 'RESIDENT']} />}>
          <Route path="/apartments" element={<ApartmentsPage />} />
          <Route path="/apartments/:id" element={<ApartmentDetailPage />} />
          <Route path="/residence-requests" element={<ResidenceRequestsRoute />} />
          <Route path="/receipts" element={<Suspense fallback={<PageState kind="loading" title="Đang tải phiếu thu…" />}><ReceiptsPage /></Suspense>} />
          <Route path="/donation-campaigns" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đợt đóng góp…" />}><DonationCampaignsPage /></Suspense>} />
        </Route>
        <Route element={<ProtectedRoute roles={['RESIDENT']} />}>
          <Route path="/my-household" element={<OwnHouseholdPage />} />
          <Route path="/my-requests" element={<MyRequestsPage />} />
          <Route path="/my-sepay-invoices" element={<MySepayInvoicesPage />} />
          <Route path="/my-invoices" element={<Suspense fallback={<PageState kind="loading" title="Đang tải hóa đơn…" />}><MyInvoicesPage /></Suspense>} />
          <Route path="/my-invoices/:id" element={<Suspense fallback={<PageState kind="loading" title="Đang tải hóa đơn…" />}><MyInvoiceDetailPage /></Suspense>} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF']} />}>
          <Route path="/households" element={<HouseholdsPage />} />
          <Route path="/households/:id" element={<HouseholdDetailPage />} />
          <Route path="/residents" element={<ResidentsPage />} />
          <Route path="/residence-registrations" element={<ResidenceRegistrationsPage />} />
          <Route path="/residence-events" element={<ResidenceEventsPage />} />
          <Route path="/fee-types" element={<FeeTypesPage />} />
          <Route path="/invoice-statistics" element={<Suspense fallback={<PageState kind="loading" title="Đang tải thống kê…" />}><InvoiceStatisticsPage /></Suspense>} />
          <Route path="/payment-reconciliation" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đối soát…" />}><PaymentReconciliationPage /></Suspense>} />
          <Route path="/invoices" element={<Suspense fallback={<PageState kind="loading" title="Đang tải hóa đơn…" />}><InvoicesPage /></Suspense>} />
          <Route path="/invoices/:id" element={<Suspense fallback={<PageState kind="loading" title="Đang tải hóa đơn…" />}><InvoiceDetailPage /></Suspense>} />
          <Route path="/fee-periods" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đợt thu phí…" />}><FeePeriodsPage /></Suspense>} />
          <Route path="/fee-periods/:id" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đợt thu phí…" />}><FeePeriodDetailPage /></Suspense>} />
          <Route path="/sepay-invoices" element={<SepayInvoicesPage />} />
          <Route path="/donations" element={<DonationsPage />} />
          <Route path="/residents/:id" element={<ResidentDetailPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF']} />}>
          <Route path="/users" element={<UsersPage />} />
          <Route path="/users/*" element={<StatusPage code={404} />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN']} />}>
          {import.meta.env.DEV && <Route path="/dev/ui" element={<UiPreviewPage />} />}

        </Route>
      </Route>
    </Route>
    <Route path="*" element={<StatusRoute code={404} />} />
  </Routes>
}

function ResidenceRequestsRoute() {
  const { user } = useAuth()
  const { search } = useLocation()
  const params = new URLSearchParams(search)
  if (user?.role !== 'RESIDENT') return <ResidenceRequestsPage />
  if (params.get('action') === 'add-member') return <Navigate replace to="/my-household?action=add-member" />
  if (params.get('memberId')) return <Navigate replace to={`/my-household?editMemberId=${encodeURIComponent(params.get('memberId')!)}`} />
  return <Navigate replace to="/my-requests" />
}

function FoundationPage() {
  const [data, setData] = useState<Health | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setData(null)
    api<Health>('/health', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu.')
        }
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  return (
    <main className="shell">
      <header className="brand"><span className="brand-mark">B</span> BlueMoon <Link className="login-link" to="/login">Đăng nhập <AppIcon name="next" /></Link></header>
      <section className="intro">
        <p className="eyebrow">QUẢN LÝ CHUNG CƯ</p>
        <h1>Một khởi đầu rõ ràng<br />cho ngôi nhà chung.</h1>
        <p className="description">Nền tảng quản lý căn hộ, cư dân và các khoản thu của BlueMoon.</p>
      </section>
      <section className="panel" aria-labelledby="status-title" aria-busy={loading}>
        <div className="panel-heading">
          <div><p className="eyebrow">TRẠNG THÁI DỊCH VỤ</p><h2 id="status-title">Kết nối hệ thống</h2></div>
          <span className={`status ${error ? 'status-error' : ''}`}>{loading ? 'Đang kiểm tra' : error ? 'Cần kiểm tra' : 'Đã kết nối'}</span>
        </div>
        {loading ? <p role="status">Đang đọc dữ liệu từ máy chủ…</p> : error ? (
          <div className="error" role="alert">
            <p>{error}</p>
            <p className="muted">Dịch vụ đang chưa sẵn sàng. Bạn có thể thử kiểm tra kết nối lại.</p>
            <button onClick={() => setAttempt(value => value + 1)}>Thử lại</button>
          </div>
        ) : data && (
          <>
            <div className="stats">
              <article><span>Database</span><strong>{data.database}</strong><small>Đã đọc dữ liệu thực</small></article>
              <article><span>Ứng dụng</span><strong>{data.application}</strong><small>Máy chủ đã phản hồi</small></article>
              <article><span>Trạng thái</span><strong>{data.status}</strong><small>Kết nối database đã được kiểm tra</small></article>
            </div>
            <p className="footnote">Hệ thống đã sẵn sàng. Đăng nhập để sử dụng các chức năng quản lý.</p>
          </>
        )}
      </section>
      <footer>BlueMoon</footer>
    </main>
  )
}
