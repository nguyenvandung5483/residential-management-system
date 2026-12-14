import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../../lib/api'
import { formatDate } from '../../lib/format'
import { Modal } from '../../components/ui/Modal'
import { Table } from '../../components/ui/Table'
import { PageState } from '../../components/ui/PageState'
import { typeLabels, statusLabels } from './types'
import type { Vehicle, ParkingHistory } from './types'
export function VehicleDetail({ id, onClose }: { id: string; onClose: () => void }) {
  const [data, setData] = useState<{ vehicle: Vehicle; history: ParkingHistory[] } | null>(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setData(null); setError('')
    Promise.all([api<Vehicle>(`/vehicles/${id}`, { signal: controller.signal }), api<ParkingHistory[]>(`/vehicles/${id}/history`, { signal: controller.signal })])
      .then(([vehicle, history]) => { if (!controller.signal.aborted) setData({ vehicle, history }) })
      .catch((e: unknown) => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được chi tiết') })
    return () => controller.abort()
  }, [id, attempt])
  return <Modal open title="Chi tiết phương tiện" onClose={onClose}>
    {error ? <PageState kind="error" title="Không tải được phương tiện" description={error} onRetry={() => setAttempt(v => v + 1)} /> : !data ? <PageState kind="loading" title="Đang tải…" /> : <>
      <dl className="account-details">
        <div><dt>Biển số</dt><dd>{data.vehicle.licensePlate}</dd></div>
        <div><dt>Loại phương tiện</dt><dd>{typeLabels[data.vehicle.vehicleType]}</dd></div>
        <div><dt>Hộ gia đình</dt><dd><Link to={`/households/${data.vehicle.householdId}`} onClick={onClose}>Căn {data.vehicle.apartmentCode} · {data.vehicle.headName || 'Chưa cập nhật chủ hộ'}</Link></dd></div>
        <div><dt>Trạng thái</dt><dd>{statusLabels[data.vehicle.status]}</dd></div>
        <div><dt>Ngày bắt đầu</dt><dd>{data.vehicle.startDate ? formatDate(data.vehicle.startDate) : '—'}</dd></div>
        <div><dt>Ngày kết thúc</dt><dd>{data.vehicle.endDate ? formatDate(data.vehicle.endDate) : '—'}</dd></div>
      </dl>
      <h3>Lịch sử đăng ký gửi xe</h3>
      <Table caption="Lịch sử đăng ký gửi xe" rows={data.history} rowKey={h => h.id} columns={[
        { key: 'plate', title: 'Biển số', render: h => h.licensePlate },
        { key: 'type', title: 'Loại xe', render: h => typeLabels[h.vehicleType] },
        { key: 'apartment', title: 'Căn hộ', render: h => h.apartmentCode },
        { key: 'start', title: 'Bắt đầu', render: h => formatDate(h.startDate) },
        { key: 'end', title: 'Kết thúc', render: h => h.endDate ? formatDate(h.endDate) : '—' },
        { key: 'status', title: 'Trạng thái', render: h => statusLabels[h.status] },
      ]} />
    </>}
  </Modal>
}
