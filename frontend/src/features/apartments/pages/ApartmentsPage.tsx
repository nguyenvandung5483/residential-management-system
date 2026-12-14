import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Navigate, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatArea, formatDate } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { PageState } from '../../../components/ui/PageState'
import { Pagination } from '../../../components/ui/Pagination'
import { PageHeader } from '../../../components/ui/PageHeader'
import { DropdownSelect } from '../../../components/ui/DropdownSelect'
import { StatCard } from '../../../components/ui/StatCard'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ApartmentForm } from '../components/ApartmentForm'
import { AppIcon } from '../../../components/ui/AppIcon'
import type { Apartment, ApartmentPage } from '../types'
import '../apartments-list.css'

export function ApartmentsPage() {
  const { user: exportUser } = useAuth()
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const isResident = user?.role === 'RESIDENT'
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const floor = params.get('floor') || ''
  const occupancy = params.get('occupancy') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'code,asc'
  const [search, setSearch] = useState(q)
  const [floorInput, setFloorInput] = useState(floor)
  const [filterError, setFilterError] = useState('')
  const [data, setData] = useState<ApartmentPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ apartment: Apartment | null } | null>(null)
  const [statistics, setStatistics] = useState<{ total: number; occupied: number; vacant: number } | null>(null)
  const [statisticsError, setStatisticsError] = useState('')
  useEffect(() => {
    if (!canManage) return
    const controller = new AbortController()
    setStatistics(null)
    setStatisticsError('')
    api<{ total: number; occupied: number; vacant: number }>('/apartments/statistics', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setStatistics(result) })
      .catch(() => { if (!controller.signal.aborted) setStatisticsError('Không tải được thống kê căn hộ.') })
    return () => controller.abort()
  }, [canManage, attempt])
  useEffect(() => { setSearch(q); setFloorInput(floor); setFilterError('') }, [q, floor])
  const detailUrl = (id: string) => `/apartments/${id}${params.size ? `?${params}` : ''}`
  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }
      return next
    })
  }
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams({ q, occupancy, page: String(page), size: String(size), sort })
    if (floor) query.set('floor', floor)
    api<ApartmentPage>('/apartments?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => { const next = new URLSearchParams(current); next.set('page', String(Math.max(0, result.totalPages - 1))); return next }, { replace: true })
          return
        }
        setData(result)
      })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được căn hộ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, floor, occupancy, page, size, sort, attempt, setParams])
  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (floorInput && (!/^\d+$/.test(floorInput) || Number(floorInput) < 1 || Number(floorInput) > 30)) { setFilterError('Tầng là số nguyên từ 1 đến 30.'); return }
    setFilterError('')
    updateQuery({ q: search.trim(), floor: floorInput, page: '0' })
  }
  function saved(apartment: Apartment) {
    setNotice(`Đã ${editor?.apartment ? 'cập nhật' : 'thêm'} căn hộ ${apartment.code}.`)
    setEditor(null)
    setAttempt(value => value + 1)
  }
  async function exportExcel() {
    const rows = await fetchAllPages<Apartment>(p => {
      const query = new URLSearchParams({ q, occupancy, page: String(p), size: '100', sort })
      if (floor) query.set('floor', floor)
      return api<ApartmentPage>('/apartments?' + query)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng căn hộ', value: rows.length }, { label: 'Căn hộ có người ở', value: rows.filter(row => row.occupied && row.household).length }, { label: 'Tổng diện tích (m²)', value: rows.reduce((sum, row) => sum + Number(row.area), 0) }],
      reportTitle: 'Danh sách căn hộ',
      filters: { 'Từ khóa': q, 'Tầng': floor, 'Tình trạng': occupancy === 'OCCUPIED' ? 'Có người ở' : occupancy === 'VACANT' ? 'Còn trống' : 'Tất cả', 'Sắp xếp': describeExcelSort(sort) },
      fileName: 'danh-sach-can-ho',
      sheetName: 'CanHo',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Mã căn hộ', value: r => r.code, width: 16 },
        { header: 'Tầng', value: r => r.floor, width: 10 },
        { header: 'Diện tích (m²)', value: r => r.area, width: 16 },
        { header: 'Tình trạng cư trú', value: r => (r.occupied && r.household ? 'Đang có hộ cư trú' : 'Còn trống'), width: 22 },
        { header: 'Chủ hộ đang cư trú', value: r => r.household?.representative?.fullName || '—', width: 26 },
        { header: 'Số nhân khẩu', value: r => r.household?.memberCount ?? 0, width: 14 },
        { header: 'Ngày chuyển vào', value: r => r.household?.moveInDate, width: 16 },
      ],
      rows,
    })
  }
  if (isResident && !loading && !error && data?.items.length === 1) {
    return <Navigate to={`/apartments/${data.items[0].id}`} replace />
  }
  return <ListPageLayout className="apartment-list-page">
    <PageHeader title={isResident ? 'Căn hộ của tôi' : 'Căn hộ'}
      description={isResident ? 'Xem thông tin căn hộ của hộ gia đình đang cư trú.' : 'Quản lý mã căn hộ, tầng, diện tích và tình trạng cư trú.'}
      actions={canManage && <><Button onClick={() => { setNotice(''); setEditor({ apartment: null }) }}><AppIcon name="plus" />Thêm căn hộ</Button></>} />
    {canManage && <StatCardGroup className="apartment-statistics" label="Thống kê toàn bộ căn hộ">
      {([{ key: 'total', label: 'Tổng căn hộ', icon: 'building', tone: 'primary' }, { key: 'occupied', label: 'Đang có hộ cư trú', icon: 'people', tone: 'success' }, { key: 'vacant', label: 'Căn hộ trống', icon: 'vacant', tone: 'neutral' }] as const).map(item =>
        <StatCard key={item.key} label={item.label} icon={<AppIcon name={item.icon} />} tone={item.tone}
          onClick={() => updateQuery({ occupancy: item.key === 'total' ? '' : item.key === 'occupied' ? 'OCCUPIED' : 'VACANT', page: '0' })}
          selected={occupancy === (item.key === 'total' ? '' : item.key === 'occupied' ? 'OCCUPIED' : 'VACANT')}
          value={statistics ? statistics[item.key].toLocaleString('vi-VN') : '—'} />)}
      {statisticsError && <p className="login-error" role="alert">{statisticsError} <ActionButton action="refresh" variant="secondary" onClick={() => setAttempt(value => value + 1)}>Thử lại</ActionButton></p>}
    </StatCardGroup>}
    <DataTableCard
       className="apartments-panel" countLabel="căn hộ" title={isResident ? 'Căn hộ đang cư trú' : 'Danh sách căn hộ'} count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={canManage && (
        <FilterBar className="apartments-filters" onSubmit={filter} noValidate>
          <div className="ui-filter-fields ui-filter-fields--four">
            <SearchInput id="apartments-search" label="Tìm theo mã căn hộ" value={search} maxLength={32} placeholder="Ví dụ: A101, 1205"
              onChange={event => setSearch(event.target.value)} />
            <Input id="apartments-floor" label="Tầng" type="number" min={1} max={30} step={1} value={floorInput} placeholder="Tất cả tầng"
              error={filterError} onChange={event => { setFloorInput(event.target.value); setFilterError('') }} />
            <DropdownSelect label="Tình trạng cư trú" id="apartments-occupancy" value={occupancy}
              onValueChange={value => updateQuery({ occupancy: value, page: '0' })} options={[{value:'',label:'Tất cả tình trạng'},{value:'OCCUPIED',label:'Đang có hộ cư trú'},{value:'VACANT',label:'Còn trống'}]} />
            <DropdownSelect label="Sắp xếp" id="apartments-sort" value={sort}
              onValueChange={value => updateQuery({ sort: value, page: '0' })} options={[{value:'code,asc',label:'Mã căn A–Z'},{value:'floor,asc',label:'Tầng tăng dần'},{value:'area,desc',label:'Diện tích giảm dần'},{value:'createdAt,desc',label:'Mới nhất'}]} />
          </div>
            <div className="ui-filter-actions">
              <ActionButton action="clearFilters" variant="secondary" onClick={() => { setParams({}); setSearch(''); setFloorInput(''); setFilterError('') }}>Xóa bộ lọc</ActionButton>
              <ActionButton action="search" type="submit">Tìm kiếm</ActionButton>
            {canManage && <ExportExcelButton onExport={exportExcel} />}</div>
        </FilterBar>
      )}>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      {isResident && !loading && !error && !(data?.items.length) ? (
        <PageState kind="empty" title="Chưa có căn hộ đang cư trú" description="Tài khoản của bạn hiện chưa gắn với hộ gia đình đang cư trú tại căn hộ nào." />
      ) : <>
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>
      <Table caption="Thông tin căn hộ trong tòa nhà" rows={data?.items || []} rowKey={apartment => apartment.id} loading={loading} error={error}
        onRetry={() => setAttempt(value => value + 1)} columns={[
          { key: 'code', title: 'Mã căn hộ', render: apartment => <strong>{apartment.code}</strong> },
          { key: 'floor', title: 'Tầng', render: apartment => apartment.floor },
          { key: 'area', title: 'Diện tích', align: 'right', render: apartment => formatArea(apartment.area) },
          {
            key: 'occupied',
            title: 'Tình trạng cư trú',
            render: apartment => apartment.occupied && apartment.household
              ? <>
                <Badge tone="success">Đang có hộ cư trú</Badge>
              </>
              : <Badge tone="neutral">Còn trống</Badge>,
          },
          { key: 'head', title: 'Chủ hộ đang cư trú', render: apartment => apartment.occupied && apartment.household?.representative
            ? <><strong>{apartment.household.representative.fullName}</strong><div className="muted">{apartment.household.memberCount} nhân khẩu</div></>
            : '—' },
          { key: 'moveIn', title: 'Ngày chuyển vào', render: apartment => formatDate(apartment.household?.moveInDate) },
          { key: 'actions', title: 'Thao tác', render: apartment => <RowActions>
            <IconButton action="view" label="Xem chi tiết" to={detailUrl(apartment.id)} />
            {canManage && <IconButton action="edit" label="Chỉnh sửa căn hộ" tooltipLabel="Chỉnh sửa căn hộ" onClick={() => { setNotice(''); setEditor({ apartment }) }} />}</RowActions> },
        ]} />
      </>}
      {canManage && !loading && !error && !!data?.totalElements && (
          <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => updateQuery({ page: String(next - 1) })} sizeControl={<DropdownSelect label="Mỗi trang" id="apartments-page-size" value={String(size)}
          onValueChange={value => updateQuery({ size: value, page: '0' })} options={[{value:'10',label:'10 căn hộ'},{value:'20',label:'20 căn hộ'},{value:'50',label:'50 căn hộ'}]} />} />
      )}
    </DataTableCard>
    {editor && <ApartmentForm apartment={editor.apartment} onClose={() => setEditor(null)} onSaved={saved} />}
  </ListPageLayout>
}
