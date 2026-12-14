import { SelectControl } from '../../components/ui/SelectControl'
import { ActionButton } from '../../components/ui/ActionButton'
import { useEffect, useRef, useState } from 'react'
import { api } from '../../lib/api'
import { formatDate } from '../../lib/format'
import { PageHeader } from '../../components/ui/PageHeader'
import { Table } from '../../components/ui/Table'
import { Button } from '../../components/ui/Button'
import { Modal } from '../../components/ui/Modal'
import { Badge } from '../../components/ui/Badge'
import { PageState } from '../../components/ui/PageState'
import { Pagination } from '../../components/ui/Pagination'
import { MyRequestsPage } from '../residents/pages/MyRequestsPage'
import { vehicleMutation } from './api'
import { statusLabels, typeLabels, today } from './types'
import type { Vehicle, VehiclePage, VehicleType } from './types'
import './vehicles.css'

function OwnVehicleDetail({ id, onClose }: { id: string; onClose: () => void }) {
  const [data, setData] = useState<Vehicle | null>(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setData(null); setError('')
    api<Vehicle>('/my-vehicles/' + id, { signal: controller.signal })
      .then(v => { if (!controller.signal.aborted) setData(v) })
      .catch((e: unknown) => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được phương tiện') })
    return () => controller.abort()
  }, [id, attempt])
  return <Modal open title="Chi tiết phương tiện của hộ" onClose={onClose}>
    {error ? <PageState kind="error" description={error} onRetry={() => setAttempt(v => v + 1)} /> : !data ? <PageState kind="loading" /> : <dl className="account-details">
      <div><dt>Biển số</dt><dd>{data.licensePlate}</dd></div><div><dt>Loại xe</dt><dd>{typeLabels[data.vehicleType]}</dd></div>
      <div><dt>Căn hộ</dt><dd>{data.apartmentCode}</dd></div><div><dt>Trạng thái</dt><dd>{statusLabels[data.status]}</dd></div>
      <div><dt>Bắt đầu gửi</dt><dd>{formatDate(data.startDate)}</dd></div><div><dt>Kết thúc gửi</dt><dd>{data.endDate ? formatDate(data.endDate) : '—'}</dd></div>
    </dl>}
  </Modal>
}
export function MyVehiclesPage() {
  const [data, setData] = useState<VehiclePage | null>(null)
  const [page, setPage] = useState(0)
  const [attempt, setAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [detail, setDetail] = useState<string | null>(null)
  const [form, setForm] = useState<{ vehicle?: Vehicle } | null>(null)
  const [plate, setPlate] = useState('')
  const [type, setType] = useState<VehicleType>('MOTORBIKE')
  const [date, setDate] = useState(today())
  const [reason, setReason] = useState('')
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  useEffect(() => {
    const refresh = () => setAttempt(value => value + 1)
    window.addEventListener('focus', refresh)
    return () => window.removeEventListener('focus', refresh)
  }, [])
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    api<VehiclePage>('/my-vehicles?' + new URLSearchParams({ page: String(page), size: '20' }), { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((e: unknown) => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được phương tiện của hộ') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [page, attempt])
  function open(vehicle?: Vehicle) { setForm({ vehicle }); setPlate(''); setType('MOTORBIKE'); setDate(today()); setReason(''); setFormError('') }
  async function send() {
    if (pending.current || !form) return
    pending.current = true; setBusy(true); setFormError('')
    try {
      await vehicleMutation(form.vehicle ? '/residence-requests/stop-vehicle' : '/residence-requests/register-vehicle',
        form.vehicle ? { vehicleId: form.vehicle.id, endDate: date, reason: reason.trim() } : { licensePlate: plate, vehicleType: type, startDate: date, reason: reason.trim() })
      setForm(null); setNotice('Đã gửi yêu cầu. Thông tin gửi xe chỉ thay đổi sau khi Ban quản trị chấp thuận.')
      setAttempt(v => v + 1); window.dispatchEvent(new Event('vehicle-requests:changed'))
    } catch (e) { setFormError(e instanceof Error ? e.message : 'Không gửi được yêu cầu') }
    finally { pending.current = false; setBusy(false) }
  }
  return <>
    <PageHeader title="Phương tiện của hộ gia đình" description="Xem phương tiện và gửi yêu cầu đăng ký hoặc ngừng gửi xe. Ban quản trị sẽ kiểm tra và xét duyệt." actions={!error && !loading ? <Button onClick={() => open()}>Yêu cầu đăng ký gửi xe</Button> : undefined} />
    {notice && <p className="profile-success" role="status">{notice}</p>}
    <Table caption="Phương tiện của hộ" rows={data?.items || []} rowKey={v => v.id} loading={loading} error={error} onRetry={() => setAttempt(v => v + 1)} columns={[
      { key: 'plate', title: 'Biển số', render: v => <button className="vehicle-detail-link" onClick={() => setDetail(v.id)}>{v.licensePlate}</button> },
      { key: 'type', title: 'Loại xe', render: v => typeLabels[v.vehicleType] },
      { key: 'date', title: 'Bắt đầu', render: v => formatDate(v.startDate) },
      { key: 'end', title: 'Kết thúc', render: v => v.endDate ? formatDate(v.endDate) : '—' },
      { key: 'status', title: 'Trạng thái', render: v => <Badge tone={v.status === 'ACTIVE' ? 'success' : 'neutral'}>{statusLabels[v.status]}</Badge> },
      { key: 'action', title: 'Thao tác', render: v => <div className="vehicle-actions"><ActionButton action="view" variant="secondary" onClick={() => setDetail(v.id)}>Chi tiết</ActionButton>{v.status === 'ACTIVE' && <Button variant="secondary" onClick={() => open(v)}>Yêu cầu ngừng gửi</Button>}</div> },
    ]} />
    {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={20} total={data.totalElements} onPageChange={p => setPage(p - 1)} />}
    <MyRequestsPage vehicleOnly reloadKey={attempt} />
    {detail && <OwnVehicleDetail id={detail} onClose={() => setDetail(null)} />}
    {form && <Modal open title={form.vehicle ? 'Yêu cầu ngừng gửi xe ' + form.vehicle.licensePlate : 'Yêu cầu đăng ký gửi xe'} onClose={() => setForm(null)} busy={busy}>
      <form onSubmit={e => { e.preventDefault(); void send() }}><fieldset disabled={busy} className="vehicle-form">
        {!form.vehicle && <><div className="ui-field"><label htmlFor="own-plate">Biển số</label><input className="ui-input" id="own-plate" required maxLength={40} value={plate} onChange={e => setPlate(e.target.value)} autoFocus /></div>
          <div className="ui-field"><label htmlFor="own-type">Loại xe</label><SelectControl className="ui-input" id="own-type" value={type} onChange={e => setType(e.target.value as VehicleType)}>{Object.entries(typeLabels).map(([v, l]) => <option key={v} value={v}>{l}</option>)}</SelectControl></div></>}
        <div className="ui-field"><label htmlFor="own-date">{form.vehicle ? 'Ngày ngừng gửi đề nghị' : 'Ngày bắt đầu gửi'}</label><input className="ui-input" id="own-date" type="date" required min={form.vehicle?.startDate || undefined} max={form.vehicle ? today() : '9999-12-31'} value={date} onChange={e => setDate(e.target.value)} /></div>
        <div className="ui-field"><label htmlFor="own-reason">Lý do yêu cầu</label><textarea className="ui-input" id="own-reason" required maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></div>
      </fieldset>{formError && <p className="login-error" role="alert">{formError}</p>}
        <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={() => setForm(null)}>Hủy</Button><Button type="submit" disabled={busy}>{busy ? 'Đang gửi…' : 'Gửi yêu cầu'}</Button></div>
      </form>
    </Modal>}
  </>
}
