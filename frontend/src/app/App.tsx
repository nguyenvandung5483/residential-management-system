import { IntegrationSettingsPage } from '../features/settings/IntegrationSettingsPage'
import { IntroductionPage } from './IntroductionPage'
import { ErrorBoundary } from './ErrorBoundary'
import { NotificationsPage } from '../features/billing/NotificationsPage'
import { pageTitle } from './pageTitle'
import { StatisticsLayout, StatisticsRedirect } from '../features/invoice-statistics/StatisticsLayout'
import { lazy, Suspense, useEffect } from 'react'
import { LoginPage } from '../features/auth/pages/LoginPage'
import { ResetPasswordPage } from '../features/auth/pages/ResetPasswordPage'
import { Navigate, Route, Routes, useLocation } from 'react-router'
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
import { UnifiedInvoicesPage, UnifiedInvoiceDetailPage } from '../features/billing/UnifiedInvoicesPage'
import { DonationsPage } from '../features/billing/DonationsPage'
import { MyInvoicesPage as MySepayInvoicesPage } from '../features/billing/MyInvoicesPage'
import { UsersPage } from '../features/users/pages/UsersPage'
import { ApartmentsPage } from '../features/apartments/pages/ApartmentsPage'
import { ApartmentDetailPage } from '../features/apartments/pages/ApartmentDetailPage'
import { HouseholdsPage } from '../features/households/pages/HouseholdsPage'
import { HouseholdDetailPage } from '../features/households/pages/HouseholdDetailPage'
import { VehiclesPage } from '../features/vehicles/VehiclesPage'
import { MyVehiclesPage } from '../features/vehicles/MyVehiclesPage'
import { ResidentsPage } from '../features/residents/pages/ResidentsPage'
import { FeeTypesPage } from '../features/fees/pages/FeeTypesPage'
import { PageState } from '../components/ui/PageState'
import { ResidentDetailPage } from '../features/residents/pages/ResidentDetailPage'
import { ResidenceRequestsPage } from '../features/residents/pages/ResidenceRequestsPage'
import { ResidenceRegistrationsPage } from '../features/residents/pages/ResidenceRegistrationsPage'
import { ResidenceEventsPage } from '../features/residents/pages/ResidenceEventsPage'

const FeePeriodsPage = lazy(() => import('../features/fees/pages/FeePeriodsPage').then(module => ({ default: module.FeePeriodsPage })))
const FeePeriodDetailPage = lazy(() => import('../features/fees/pages/FeePeriodDetailPage').then(module => ({ default: module.FeePeriodDetailPage })))
const UtilityTariffsPage = lazy(() => import('../features/utility/UtilityTariffsPage').then(module => ({ default: module.UtilityTariffsPage })))
const InvoiceStatisticsPage = lazy(() => import('../features/invoice-statistics/InvoiceStatisticsPage').then(module => ({ default: module.InvoiceStatisticsPage })))
const PaymentReconciliationPage = lazy(() => import('../features/invoice-statistics/PaymentReconciliationPage').then(module => ({ default: module.PaymentReconciliationPage })))
const ReceiptsPage = lazy(() => import('../features/receipts/pages/ReceiptsPage').then(module => ({ default: module.ReceiptsPage })))
const DonationCampaignsPage = lazy(() => import('../features/donations/DonationCampaignsPage').then(module => ({ default: module.DonationCampaignsPage })))
const ResidencyStatisticsPage = lazy(() => import('../features/reports/ResidencyStatisticsPage').then(module => ({ default: module.ResidencyStatisticsPage })))

export function App() {
  const location = useLocation()
  useEffect(() => {
    document.title = `${pageTitle(location.pathname, import.meta.env.DEV)} | BlueMoon`
    window.scrollTo(0, 0)
    const main = document.getElementById('main-content')
    main?.scrollTo(0, 0)
    main?.focus({ preventScroll: true })
  }, [location.pathname])
  return <ErrorBoundary><Routes>
    <Route path="/" element={<IntroductionPage />} />
    <Route path="/403" element={<StatusRoute code={403} />} />
    <Route element={<GuestRoute />}><Route path="/login" element={<LoginPage />} /><Route path="/reset-password" element={<ResetPasswordPage />} /></Route>
    <Route element={<ProtectedRoute />}>
      <Route element={<AppLayout />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/notifications" element={<NotificationsPage />} />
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
          <Route path="/my-vehicles" element={<MyVehiclesPage />} />
          <Route path="/my-requests" element={<MyRequestsPage />} />
          <Route path="/my-sepay-invoices" element={<Navigate replace to="/my-invoices" />} />
          <Route path="/my-invoices" element={<MySepayInvoicesPage />} />
          <Route path="/my-invoices/:id" element={<Navigate replace to="/my-invoices" />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF']} />}>
          <Route path="/households" element={<HouseholdsPage />} />
          <Route path="/households/:id" element={<HouseholdDetailPage />} />
          <Route path="/vehicles" element={<VehiclesPage />} />
          <Route path="/vehicle-requests" element={<ResidenceRequestsPage vehicleOnly />} />
          <Route path="/residents" element={<ResidentsPage />} />
          <Route path="/residence-registrations" element={<ResidenceRegistrationsPage />} />
          <Route path="/residence-events" element={<ResidenceEventsPage />} />
          <Route path="/fee-types" element={<FeeTypesPage />} />
          <Route path="/utility-tariffs" element={<Suspense fallback={<PageState kind="loading" title="Đang tải biểu giá điện, nước…" />}><UtilityTariffsPage /></Suspense>} />
          <Route path="/statistics" element={<StatisticsLayout />}>
            <Route index element={<StatisticsRedirect section="donations" />} />
            <Route path="donations" element={<DonationsPage />} />
            <Route path="fees" element={<InvoiceStatisticsPage />} />
            <Route path="residency" element={<ResidencyStatisticsPage />} />
          </Route>
          <Route path="/invoice-statistics" element={<StatisticsRedirect section="fees" />} />
          <Route path="/payment-reconciliation" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đối soát…" />}><PaymentReconciliationPage /></Suspense>} />
          <Route path="/invoices" element={<UnifiedInvoicesPage />} />
          <Route path="/invoices/:id" element={<UnifiedInvoiceDetailPage />} />
          <Route path="/fee-periods" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đợt thu phí…" />}><FeePeriodsPage /></Suspense>} />
          <Route path="/fee-periods/:id" element={<Suspense fallback={<PageState kind="loading" title="Đang tải đợt thu phí…" />}><FeePeriodDetailPage /></Suspense>} />
          <Route path="/sepay-invoices" element={<InvoiceRedirect />} />
          <Route path="/donations" element={<StatisticsRedirect section="donations" />} />
          <Route path="/residents/:id" element={<ResidentDetailPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF']} />}>
          <Route path="/users" element={<UsersPage />} />
          <Route path="/users/*" element={<StatusPage code={404} />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN']} />}>
          <Route path="/settings/integrations" element={<IntegrationSettingsPage />} />
          {import.meta.env.DEV && <Route path="/dev/ui" element={<UiPreviewPage />} />}

        </Route>
      </Route>
    </Route>
    <Route path="*" element={<StatusRoute code={404} />} />
  </Routes></ErrorBoundary>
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

function InvoiceRedirect() {
  const { search, hash } = useLocation()
  return <Navigate replace to={`/invoices${search}${hash}`} />
}
