import { ActionButton } from '../../components/ui/ActionButton'
import { FilterBar, RowActions, SearchInput } from '../../components/ui/ListPageLayout'
import { Select } from '../../components/ui/Select'
import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api } from '../../lib/api'
import { formatDate } from '../../lib/format'
import { exportToExcel, fetchAllPages } from '../../lib/excelExport'
import { ExportExcelButton } from '../../components/ui/ExportExcelButton'
import { StatCard } from '../../components/ui/StatCard'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { Badge } from '../../components/ui/Badge'
import { Table } from '../../components/ui/Table'
import { Pagination } from '../../components/ui/Pagination'
import { PageState } from '../../components/ui/PageState'
import { Modal } from '../../components/ui/Modal'
import { VehicleEditor } from './VehicleEditor'
import { VehicleDetail } from './VehicleDetail'
import { vehicleMutation } from './api'
import { statusLabels, today, typeLabels } from './types'
import type { Vehicle, VehiclePage } from './types'
import { householdReturnTo } from '../households/householdNavigation'
export { HouseholdVehicles } from './HouseholdVehicles'
import './vehicles.css'

type VehicleStats = {
  totalActive: number
  motorbikeActive: number
  carActive: number
}

export function VehiclesPage() {
  const [stats, setStats] = useState<VehicleStats | null>(null)
  const [pendingRequests, setPendingRequests] = useState<number | null>(null)
  useEffect(() => {
    const controller = new AbortController()
    api<VehicleStats>('/vehicles/statistics', { signal: controller.signal })
      .then(setStats)
      .catch(() => {})
    api<{ PENDING: number }>('/residence-requests/statistics?scope=VEHICLE', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setPendingRequests(result.PENDING) })
      .catch(() => {})
    return () => controller.abort()
  }, [])
  return (
    <>
      <div className="vehicle-statistics">
        <StatCard label="Tổng xe đang gửi" icon={<AppIcon name="parking" />} tone="primary" value={stats ? stats.totalActive.toLocaleString('vi-VN') : '—'} />
        <StatCard label="Xe máy" icon={<AppIcon name="motorbike" />} tone="neutral" value={stats ? stats.motorbikeActive.toLocaleString('vi-VN') : '—'} />
        <StatCard label="Ô tô" icon={<AppIcon name="car" />} tone="neutral" value={stats ? stats.carActive.toLocaleString('vi-VN') : '—'} />
        <Link className="vehicle-request-card" to="/vehicle-requests?status=PENDING" aria-label="Xem và xét duyệt yêu cầu phương tiện đang chờ">
          <StatCard label="Yêu cầu" description="Chờ xét duyệt" icon={<AppIcon name="residenceRequest" />} tone="warning" value={pendingRequests === null ? '—' : pendingRequests.toLocaleString('vi-VN')} />
        </Link>
      </div>
      <VehicleList />
    </>
  )
}
function VehicleList({ householdId, allowCreate = true }: { householdId?: string; allowCreate?: boolean }) {
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const returnTo = householdReturnTo(params.get('returnTo'))
  const fixedHouseholdId = householdId || params.get('householdId') || undefined
  function finishLinkedAction() {
    if (returnTo) { navigate(returnTo); return }
    setParams(current => { const next = new URLSearchParams(current); next.delete('action'); next.delete('vehicleId'); return next }, { replace: true })
  }
  const prefix = householdId ? 'vehicle' : ''
  const q = params.get(prefix + 'q') || ''
  const type = params.get(prefix + 'type') || ''
  const status = params.get(prefix + 'status') || ''
  const page = Math.max(0, Number(params.get(prefix + 'page')) || 0)
  const [search, setSearch] = useState(q)
  const [data, setData] = useState<VehiclePage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [editor, setEditor] = useState<{ vehicle?: Vehicle; registerAgain?: boolean } | null>(params.get('action') === 'register' ? {} : null)
  const [detail, setDetail] = useState<string | null>(/^\d+$/.test(params.get('vehicleId') || '') ? params.get('vehicleId') : null)
  const [stopping, setStopping] = useState<Vehicle | null>(null)
  const [endDate, setEndDate] = useState(today())
  const [stopError, setStopError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const [notice, setNotice] = useState('')
  function query(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [key, value] of Object.entries(values)) { if (value) next.set(prefix + key, value); else next.delete(prefix + key) }
      return next
    })
  }
  useEffect(() => { setSearch(q) }, [q])
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    const queryParams = new URLSearchParams({ q, type, status, page: String(page), size: '20' })
    if (fixedHouseholdId) queryParams.set('householdId', fixedHouseholdId)
    api<VehiclePage>('/vehicles?' + queryParams, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => { const next = new URLSearchParams(current); next.set(prefix + 'page', String(Math.max(0, result.totalPages - 1))); return next })
        } else setData(result)
      })
      .catch((e: unknown) => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được phương tiện') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, type, status, page, fixedHouseholdId, attempt, prefix, setParams])
  async function stop() {
    if (!stopping || pending.current) return
    pending.current = true; setBusy(true); setStopError('')
    try {
      await vehicleMutation('/vehicles/' + stopping.id + '/stop', { endDate })
      setStopping(null); setNotice('Đã ngừng gửi xe và lưu lịch sử.'); setAttempt(v => v + 1)
    } catch (e) { setStopError(e instanceof Error ? e.message : 'Không ngừng gửi được') }
    finally { pending.current = false; setBusy(false) }
  }
  async function exportExcel() {
    const queryParams = new URLSearchParams({ q, type, status })
    if (fixedHouseholdId) queryParams.set('householdId', fixedHouseholdId)
    const rows = await fetchAllPages<Vehicle>(p => api<VehiclePage>(`/vehicles?${queryParams}&page=${p}&size=100`))
    await exportToExcel({
      fileName: 'danh-sach-phuong-tien.xlsx',
      sheetName: 'Phương tiện',
      reportTitle: 'Danh sách phương tiện gửi xe',
      exportedBy: 'Ban quản trị BlueMoon',
      filters: { 'Từ khóa': q, 'Loại xe': type, 'Trạng thái': status },
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Biển số', value: r => r.licensePlate, width: 16 },
        { header: 'Loại xe', value: r => typeLabels[r.vehicleType] || r.vehicleType, width: 14 },
        { header: 'Căn hộ', value: r => r.apartmentCode, width: 12 },
        { header: 'Trạng thái', value: r => statusLabels[r.status] || r.status, width: 16 },
        { header: 'Ngày bắt đầu', value: r => formatDate(r.startDate), width: 16 },
      ],
      rows,
    })
  }
  return <div className="vehicle-list">
    {notice && <p className="profile-success" role="status">{notice}</p>}
    <div className="vehicle-actions">{allowCreate && <Button onClick={() => setEditor({})}>Đăng ký phương tiện</Button>}<span>{!loading && !error && data ? `${data.totalElements} phương tiện` : ''}</span></div>
    <FilterBar onSubmit={e => { e.preventDefault(); query({ q: search.trim(), page: '0' }) }}>
      <SearchInput label="Tìm kiếm" id={prefix + 'search'} placeholder="Biển số, căn hộ, chủ hộ" maxLength={120} value={search} onChange={e => setSearch(e.target.value)} />
      <Select label="Loại phương tiện" id={prefix + 'type'} value={type} onChange={e => query({ type: e.target.value, page: '0' })}><option value="">Tất cả loại xe</option>{Object.entries(typeLabels).map(([v, l]) => <option key={v} value={v}>{l}</option>)}</Select>
      <Select label="Trạng thái" id={prefix + 'status'} value={status} onChange={e => query({ status: e.target.value, page: '0' })}><option value="">Tất cả trạng thái</option><option value="ACTIVE">Đang gửi xe</option><option value="INACTIVE">Đã ngừng gửi</option></Select>
      <div className="ui-filter-actions"><ActionButton action="search" type="submit">Tìm kiếm</ActionButton><ActionButton action="clearFilters" variant="secondary" onClick={() => { setSearch(''); query({ q: '', type: '', status: '', page: '' }) }}>Xóa bộ lọc</ActionButton><ExportExcelButton onExport={exportExcel} /></div>
    </FilterBar>
    {loading ? <PageState kind="loading" title="Đang tải phương tiện…" /> : error ? <PageState kind="error" title="Không tải được phương tiện" description={error} onRetry={() => setAttempt(v => v + 1)} /> : !data?.items.length ? <PageState kind="empty" title="Không có phương tiện phù hợp" /> : <>
      <Table caption="Danh sách phương tiện" rows={data.items} rowKey={v => v.id} columns={[
        { key: 'plate', title: 'Biển số', render: v => <button type="button" className="vehicle-detail-link" onClick={() => setDetail(v.id)}>{v.licensePlate}</button> },
        { key: 'type', title: 'Loại xe', render: v => typeLabels[v.vehicleType] },
        { key: 'apartment', title: 'Căn hộ', render: v => v.apartmentCode },
        { key: 'head', title: 'Chủ hộ', render: v => v.headName || 'Chưa cập nhật' },
        { key: 'start', title: 'Bắt đầu', render: v => v.startDate ? formatDate(v.startDate) : '—' },
        { key: 'end', title: 'Kết thúc', render: v => v.endDate ? formatDate(v.endDate) : '—' },
        { key: 'status', title: 'Trạng thái', render: v => <Badge tone={v.status === 'ACTIVE' ? 'success' : 'neutral'}>{statusLabels[v.status]}</Badge> },
        { key: 'actions', title: 'Thao tác', render: v => <RowActions><ActionButton action="history" onClick={() => setDetail(v.id)}>Chi tiết / Lịch sử</ActionButton>{v.status === 'ACTIVE' ? <><ActionButton action="edit" onClick={() => setEditor({ vehicle: v })}>Chỉnh sửa</ActionButton><ActionButton action="deactivate" onClick={() => { setStopping(v); setEndDate(today()); setStopError('') }}>Ngừng gửi</ActionButton></> : allowCreate && <ActionButton action="activate" onClick={() => setEditor({ vehicle: v, registerAgain: true })}>Đăng ký lại</ActionButton>}</RowActions> },
      ]} />
      <Pagination page={page + 1} pageSize={20} total={data.totalElements} onPageChange={p => query({ page: String(p - 1) })} />
    </>}
    {editor && <VehicleEditor vehicle={editor.vehicle} registerAgain={editor.registerAgain} householdId={fixedHouseholdId} onClose={() => { setEditor(null); finishLinkedAction() }} onSaved={() => { setEditor(null); setAttempt(v => v + 1); setNotice('Đã lưu thông tin phương tiện.'); finishLinkedAction() }} />}
    {detail && <VehicleDetail id={detail} onClose={() => { setDetail(null); finishLinkedAction() }} />}
    {stopping && <Modal open title={`Ngừng gửi xe ${stopping.licensePlate}`} onClose={() => setStopping(null)} busy={busy}><form onSubmit={e => { e.preventDefault(); void stop() }}>
      <p>Xác nhận kết thúc đăng ký gửi xe. Lịch sử sẽ được giữ lại.</p>
      <div className="ui-field"><label htmlFor="vehicle-end">Ngày kết thúc</label><input className="ui-input" id="vehicle-end" type="date" required min={stopping.startDate || undefined} max={today()} value={endDate} disabled={busy} onChange={e => setEndDate(e.target.value)} /></div>
      {stopError && <p className="login-error" role="alert">{stopError}</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={() => setStopping(null)}>Hủy</Button><Button type="submit" variant="danger" disabled={busy}>{busy ? 'Đang lưu…' : 'Xác nhận ngừng gửi'}</Button></div>
    </form></Modal>}
  </div>
}
