import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
import { AppIcon } from '../../../components/ui/AppIcon'
import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatDate } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import type { Apartment } from '../../apartments/types'
import { StatCard } from '../../../components/ui/StatCard'
import { householdReturnTo } from '../../households/householdNavigation'
import '../residents.css'
import { householdTitle } from '../../households/types'
import type { Household } from '../../households/types'
import { ResidentFormModal } from '../components/ResidentFormModal'
import { GENDER_LABELS, RESIDENCE_STATUS_LABELS, RESIDENCE_STATUS_TONES } from '../types'
import type { Resident, ResidentPage } from '../types'

export function ResidentsPage() {
  const { user: exportUser } = useAuth()
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const returnTo = householdReturnTo(params.get('returnTo'))
  const linkedCreate = params.get('action') === 'create'
  const [fixedHousehold, setFixedHousehold] = useState<Household | null>(null)
  function finishLinkedAction() {
    if (returnTo) { navigate(returnTo); return }
    setParams(current => { const next = new URLSearchParams(current); next.delete('action'); return next }, { replace: true })
  }
  const q = params.get('q') || ''
  const apartmentId = params.get('apartmentId') || ''
  const householdId = params.get('householdId') || ''
  const active = params.get('status') || params.get('active') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'fullName,asc'

  const [search, setSearch] = useState(q)
  const [apartments, setApartments] = useState<Apartment[]>([])
  const [data, setData] = useState<ResidentPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [statistics, setStatistics] = useState<number[] | null>(null)
  const [statisticsError, setStatisticsError] = useState('')
  const [editor, setEditor] = useState<{ resident: Resident | null } | null>(linkedCreate ? { resident: null } : null)

  useEffect(() => { setSearch(q) }, [q])
  useEffect(() => {
    if (!linkedCreate || !householdId) return
    const controller = new AbortController()
    setFixedHousehold(null)
    api<Household>(`/households/${householdId}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setFixedHousehold(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hộ gia đình.') })
    return () => controller.abort()
  }, [linkedCreate, householdId])

  useEffect(() => {
    const controller = new AbortController()
    setStatistics(null)
    setStatisticsError('')
    Promise.all(['', 'true', 'false'].map(value => api<ResidentPage>(`/residents?size=1&active=${value}`, { signal: controller.signal })))
      .then(results => { if (!controller.signal.aborted) setStatistics(results.map(result => result.totalElements)) })
      .catch(() => { if (!controller.signal.aborted) setStatisticsError('Không tải được thống kê nhân khẩu.') })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    const controller = new AbortController()
    api<{ items: Apartment[] }>('/apartments?size=100&sort=code,asc', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setApartments(result.items) })
      .catch(() => {})
    return () => controller.abort()
  }, [])

  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      if ('active' in values) next.delete('status')
      for (const [key, value] of Object.entries(values)) {
        if (value) next.set(key, value)
        else next.delete(key)
      }
      return next
    })
  }

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams({ q, page: String(page), size: String(size), sort })
    if (active) query.set('active', active)
    if (apartmentId) query.set('apartmentId', apartmentId)
    if (householdId) query.set('householdId', householdId)
    api<ResidentPage>('/residents?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => {
            const next = new URLSearchParams(current)
            next.set('page', String(Math.max(0, result.totalPages - 1)))
            return next
          }, { replace: true })
          return
        }
        setData(result)
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách nhân khẩu.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, apartmentId, householdId, active, page, size, sort, attempt, setParams])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    updateQuery({ q: search.trim(), page: '0' })
  }

  async function exportExcel() {
    const rows = await fetchAllPages<Resident>(p => {
      const query = new URLSearchParams({ q, page: String(p), size: '100', sort })
      if (active) query.set('active', active)
      if (apartmentId) query.set('apartmentId', apartmentId)
      if (householdId) query.set('householdId', householdId)
      return api<ResidentPage>('/residents?' + query)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng nhân khẩu', value: rows.length }, ...Object.entries(RESIDENCE_STATUS_LABELS).map(([status, label]) => ({ label, value: rows.filter(row => row.residenceStatus === status).length }))],
      reportTitle: 'Danh sách nhân khẩu',
      filters: { 'Từ khóa': q, 'Căn hộ': apartmentId ? apartments.find(item => item.id === apartmentId)?.code || 'Đã chọn căn hộ' : 'Tất cả', 'Hộ gia đình': householdId ? fixedHousehold?.representative?.fullName || 'Đã chọn hộ gia đình' : 'Tất cả', 'Cư trú': Object.entries(RESIDENCE_STATUS_LABELS).find(([status]) => status === active)?.[1] || (active === 'true' ? 'Đang cư trú' : active === 'false' ? 'Đã chuyển đi' : 'Tất cả'), 'Sắp xếp': describeExcelSort(sort) },
      fileName: 'danh-sach-nhan-khau',
      sheetName: 'NhanKhau',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Họ và tên', value: r => r.fullName, width: 26 },
        { header: 'Ngày sinh', value: r => r.birthDate, width: 14 },
        { header: 'Giới tính', value: r => (r.gender ? GENDER_LABELS[r.gender] : '—'), width: 12 },
        { header: 'Căn hộ', value: r => r.apartmentCode || '—', width: 12 },
        { header: 'Quan hệ', value: r => (r.relationship === 'HEAD' ? 'Chủ hộ' : r.relationship), width: 14 },
        { header: 'Số CCCD', value: r => r.identityNumber, width: 16 },
        { header: 'Số điện thoại', value: r => r.phone || '—', width: 16 },
        { header: 'Trạng thái cư trú', value: r => RESIDENCE_STATUS_LABELS[r.residenceStatus], width: 18 },
      ],
      rows,
    })
  }

  return <ListPageLayout className="residents-list-page">
    <div className="residents-page-toolbar">
      <p>Tra cứu nhân khẩu, hộ gia đình và tình trạng cư trú.</p>
      {canManage && <Button onClick={() => { setNotice(''); setEditor({ resident: null }) }}><AppIcon name="addMember" />Thêm nhân khẩu</Button>}
    </div>
    <StatCardGroup label="Thống kê nhân khẩu">
      {statisticsError ? <p className="login-error" role="alert">{statisticsError} <ActionButton action="refresh" onClick={() => setAttempt(v => v + 1)}>Thử lại</ActionButton></p>
        : ([{ label: 'Tổng nhân khẩu', active: '', icon: 'people', tone: 'primary' }, { label: 'Đang cư trú', active: 'true', icon: 'residentActive', tone: 'success' }, { label: 'Đã chuyển đi', active: 'false', icon: 'moveOut', tone: 'neutral' }] as const).map((item, index) =>
          <StatCard key={item.label} label={item.label} value={statistics ? statistics[index].toLocaleString('vi-VN') : '—'} icon={<AppIcon name={item.icon} />} tone={item.tone}
            onClick={() => updateQuery({ active: item.active, page: '0' })} selected={active === item.active} />)}
    </StatCardGroup>
    <DataTableCard title="Danh sách nhân khẩu" countLabel="nhân khẩu" count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={
      <FilterBar onSubmit={filter} noValidate>
        <div className="ui-filter-fields residents-filter-fields">
        <SearchInput id="residents-search" label="Tìm nhân khẩu" value={search} maxLength={120}
          placeholder="Họ tên, SĐT, CCCD hoặc mã căn"
          onChange={event => setSearch(event.target.value)} />
        <div className="ui-field">
          <label htmlFor="residents-apartment">Căn hộ</label>
          <SelectControl id="residents-apartment" className="ui-input" value={apartmentId}
            onChange={event => updateQuery({ apartmentId: event.target.value, page: '0' })}>
            <option value="">Tất cả căn hộ</option>
            {apartments.map(apt => <option key={apt.id} value={apt.id}>{apt.code} (Tầng {apt.floor})</option>)}
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-active">Trạng thái</label>
          <SelectControl id="residents-active" className="ui-input" value={active}
            onChange={event => updateQuery({ active: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(RESIDENCE_STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            {active === 'true' && <option value="true">Đang cư trú</option>}
            {active === 'false' && <option value="false">Đã chuyển đi</option>}
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-sort">Sắp xếp</label>
          <SelectControl id="residents-sort" className="ui-input" value={sort}
            onChange={event => updateQuery({ sort: event.target.value, page: '0' })}>
            <option value="fullName,asc">Họ tên A–Z</option>
            <option value="createdAt,desc">Mới nhất</option>
            <option value="birthDate,asc">Ngày sinh tăng dần</option>
          </SelectControl>
        </div>
        </div>
        <div className="ui-filter-actions residents-filter-actions"><ActionButton action="search" type="submit">Tìm kiếm</ActionButton>
        <ActionButton action="clearFilters" variant="secondary" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton>
        {canManage && <ExportExcelButton onExport={exportExcel} />}
        </div>
      </FilterBar>}>

      {notice && <p className="profile-success" role="status">{notice}</p>}


      <Table caption="Danh sách nhân khẩu trong tòa nhà" rows={data?.items || []} rowKey={row => row.id}
        loading={loading} error={error} onRetry={() => setAttempt(v => v + 1)}
        columns={[
          {
            key: 'fullName',
            title: 'Họ và tên',
            render: row => <div className="resident-name"><span className="resident-avatar" aria-hidden="true">{row.fullName.trim().split(/\s+/).at(-1)?.charAt(0).toLocaleUpperCase('vi')}</span><strong>{row.fullName}</strong></div>,
          },
          { key: 'birthDate', title: 'Ngày sinh', render: row => formatDate(row.birthDate) },
          { key: 'gender', title: 'Giới tính', render: row => row.gender ? GENDER_LABELS[row.gender] : '—' },
          {
            key: 'apartment',
            title: 'Căn hộ',
            render: row => row.apartmentId && row.apartmentCode
              ? <Link className="apartment-link" to={`/apartments/${row.apartmentId}`}>{row.apartmentCode}</Link>
              : '—',
          },
          { key: 'relationship', title: 'Quan hệ', render: row => row.relationship === 'HEAD' ? 'Chủ hộ' : row.relationship },
          {
            key: 'contact',
            title: 'Liên hệ',
            render: row => row.phone || '—',
          },
          {
            key: 'active',
            title: 'Trạng thái cư trú',
            render: row => <Badge tone={RESIDENCE_STATUS_TONES[row.residenceStatus]}>{RESIDENCE_STATUS_LABELS[row.residenceStatus]}</Badge>,
          },
          {
            key: 'actions',
            title: 'Thao tác',
            render: row => <RowActions>
              <IconButton action="view" label="Xem chi tiết" to={`/residents/${row.id}${params.size ? `?${params}` : ''}`} />
              {canManage && <IconButton action="edit" label="Chỉnh sửa" blockedReason={!row.active ? 'Không thể chỉnh sửa nhân khẩu đã ngừng cư trú.' : undefined}
                onClick={() => { setNotice(''); setEditor({ resident: row }) }} />}
            </RowActions>,
          },
        ]} />

      {!loading && !error && !!data?.totalElements && <>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error}
          onPageChange={next => updateQuery({ page: String(next - 1) })} sizeControl={<div className="ui-field">
          <label htmlFor="residents-page-size">Mỗi trang</label>
          <SelectControl id="residents-page-size" className="ui-input" value={size}
            onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
            <option value={10}>10 nhân khẩu</option>
            <option value={20}>20 nhân khẩu</option>
            <option value={50}>50 nhân khẩu</option>
          </SelectControl>
        </div>} />
      </>}
    </DataTableCard>

    {editor && (!linkedCreate || !householdId || fixedHousehold) && (
      <ResidentFormModal resident={editor.resident} fixedHousehold={fixedHousehold ? { id: fixedHousehold.id, label: householdTitle(fixedHousehold), apartmentCode: fixedHousehold.apartment.code } : undefined} onClose={() => { setEditor(null); finishLinkedAction() }}
        onSaved={saved => {
          setEditor(null)
          setNotice(editor.resident ? `Đã cập nhật thông tin nhân khẩu ${saved.fullName}.` : `Đã thêm nhân khẩu ${saved.fullName}.`)
          setAttempt(v => v + 1)
          finishLinkedAction()
        }} />
    )}
  </ListPageLayout>
}
