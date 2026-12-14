import { Link } from 'react-router'
import { Badge } from '../../components/ui/Badge'
import { formatDate } from '../../lib/format'
import { HouseholdRecords } from '../households/components/HouseholdRecords'
import { householdAction } from '../households/householdNavigation'
import { typeLabels, statusLabels } from './types'
import type { Vehicle } from './types'

export function HouseholdVehicles({ householdId, active }: { householdId: string; active: boolean }) {
  const detail = (id: string) => householdAction('/vehicles', householdId, 'vehicles', { vehicleId: id })
  return <HouseholdRecords<Vehicle> key={householdId} title="Phương tiện của hộ gia đình" endpoint={`/vehicles?householdId=${encodeURIComponent(householdId)}`}
    actions={active && <Link className="ui-button ui-button--primary" to={householdAction('/vehicles', householdId, 'vehicles', { action: 'register' })}>Đăng ký phương tiện</Link>}
    columns={[
      { key: 'plate', title: 'Biển số', render: vehicle => <Link className="apartment-link" to={detail(vehicle.id)}>{vehicle.licensePlate}</Link> },
      { key: 'type', title: 'Loại phương tiện', render: vehicle => typeLabels[vehicle.vehicleType] },
      { key: 'start', title: 'Bắt đầu', render: vehicle => formatDate(vehicle.startDate) },
      { key: 'end', title: 'Kết thúc', render: vehicle => formatDate(vehicle.endDate) },
      { key: 'status', title: 'Trạng thái', render: vehicle => <Badge tone={vehicle.status === 'ACTIVE' ? 'success' : 'neutral'}>{statusLabels[vehicle.status]}</Badge> },
      { key: 'detail', title: 'Thao tác', render: vehicle => <Link className="apartment-link" to={detail(vehicle.id)}>Chi tiết / Lịch sử</Link> },
    ]} />
}
