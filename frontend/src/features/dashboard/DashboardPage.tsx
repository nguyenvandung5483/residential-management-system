import { useAuth } from '../auth/hooks/AuthProvider'
import { DashboardOverview } from './DashboardOverview'
import { ResidentDashboard } from './ResidentDashboard'
import './dashboard.css'

export function DashboardPage() {
  const { user } = useAuth()
  if (!user) return null
  if (user.role === 'ADMIN' || user.role === 'STAFF') {
    return <DashboardOverview fullName={user.fullName} />
  }
  return <ResidentDashboard key={user.id} fullName={user.fullName} />
}
