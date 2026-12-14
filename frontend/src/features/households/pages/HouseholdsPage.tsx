import { ActionButton } from '../../../components/ui/ActionButton'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
﻿import { SelectControl } from '../../../components/ui/SelectControl'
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
import { PageHeader } from '../../../components/ui/PageHeader'
import { AppIcon } from '../../../components/ui/AppIcon'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { HouseholdCreateModal } from '../components/HouseholdCreateModal'
import { StatCard } from '../../../components/ui/StatCard'
import { householdTitle } from '../types'
import type { HouseholdPage } from '../types'
import '../households-list.css'

export function HouseholdsPage() {
  const { user: exportUser } = useAuth()
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const active = params.get('active') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'moveInDate,desc'
  const createForApartmentId = params.get('createForApartmentId') || ''

  const [search, setSearch] = useState(q)
  const [data, setData] = useState<HouseholdPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [creating, setCreating] = useState(false)
  const [statistics, setStatistics] = useState<{ total: number; active: number; departed: number } | null>(null)
  const [statisticsError, setStatisticsError] = useState('')

  useEffect(() => { setSearch(q) }, [q])

  useEffect(() => {
    if (canManage && createForApartmentId) {
      setCreating(true)
    }
  }, [canManage, createForApartmentId])

  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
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
    api<HouseholdPage>('/households?' + query, { signal: controller.signal })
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
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ gia đình.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, active, page, size, sort, attempt, setParams])

  // Count server results across all pages, including historical residency periods.
  // Status only filters the table; the cards compare both statuses for the search.
  useEffect(() => {
    const controller = new AbortController()
    setStatistics(null)
    setStatisticsError('')
    const count = (active: string) => {
      const query = new URLSearchParams({ q, active, page: '0', size: '1' })
      return api<HouseholdPage>('/households?' + query, { signal: controller.signal })
    }
    Promise.all([count('true'), count('false')])
      .then(([current, historical]) => {
        if (!controller.signal.aborted) setStatistics({ total: current.totalElements + historical.totalElements, active: current.totalElements, departed: historical.totalElements })
      })
      .catch(() => { if (!controller.signal.aborted) setStatisticsError('Không tải được thống kê hộ gia đình.') })
    return () => controller.abort()
  }, [q, attempt])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    updateQuery({ q: search.trim(), page: '0' })
  }

  function closeCreate() {
    setCreating(false)
    if (createForApartmentId) updateQuery({ createForApartmentId: '' })
  }

  async function exportExcel() {
    const rows = await fetchAllPages<HouseholdPage['items'][number]>(p => {
      const query = new URLSearchParams({ q, page: String(p), size: '100', sort })
      if (active) query.set('active', active)
      return api<HouseholdPage>('/households?' + query)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng hộ gia đình', value: rows.length }, { label: 'Hộ đang cư trú', value: rows.filter(row => row.active).length }, { label: 'Tổng nhân khẩu của các hộ', value: rows.reduce((sum, row) => sum + row.memberCount, 0) }],
      reportTitle: 'Danh sách hộ gia đình',
      filters: { 'Từ khóa': q, 'Cư trú': active === 'true' ? 'Đang cư trú' : active === 'false' ? 'Đã chuyển đi' : 'Tất cả', 'Sắp xếp': describeExcelSort(sort) },
      fileName: 'danh-sach-ho-gia-dinh',
      sheetName: 'HoGiaDinh',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Căn hộ', value: r => r.apartment.code, width: 14 },
        { header: 'Chủ hộ', value: r => r.representative?.fullName || 'Chưa ghi nhận chủ hộ', width: 26 },
        { header: 'Số điện thoại', value: r => r.representative?.phone || '—', width: 16 },
        { header: 'Số nhân khẩu', value: r => r.memberCount, width: 14 },
        { header: 'Ngày chuyển vào', value: r => r.moveInDate, width: 16 },
        { header: 'Ngày chuyển đi', value: r => (r.moveOutDate ? r.moveOutDate : '—'), width: 16 },
        { header: 'Trạng thái cư trú', value: r => (r.active ? 'Đang cư trú' : 'Đã chuyển đi'), width: 18 },
      ],
      rows,
    })
  }

  return <ListPageLayout className="households-list-page">
    <PageHeader title="Hộ gia đình" description="Tra cứu chủ hộ, thành viên và lịch sử cư trú."
      actions={canManage && <><Button onClick={() => { setCreating(true) }}><AppIcon name="house" />Tiếp nhận hộ gia đình</Button></>} />
    <StatCardGroup className="household-statistics" label="Thống kê hộ gia đình">
      <StatCard label="Tổng số hộ gia đình" value={statistics ? statistics.total.toLocaleString('vi-VN') : '—'} icon={<AppIcon name="house" />} />
      <StatCard label="Đang cư trú" value={statistics ? statistics.active.toLocaleString('vi-VN') : '—'} tone="success" icon={<AppIcon name="residentActive" />} />
      <StatCard label="Đã chuyển đi" value={statistics ? statistics.departed.toLocaleString('vi-VN') : '—'} tone="neutral" icon={<AppIcon name="moveOut" />} />
    </StatCardGroup>
    {statisticsError && <div role="alert" className="household-statistics-error">{statisticsError} <ActionButton action="refresh" variant="secondary" onClick={() => setAttempt(value => value + 1)}>Thử lại thống kê</ActionButton></div>}
    <DataTableCard
       className="households-list-panel" title="Danh sách hộ gia đình" count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={
      <FilterBar onSubmit={filter} noValidate>
        <div className="ui-filter-fields">
        <SearchInput id="households-search" label="Tìm kiếm" value={search} maxLength={120}
          placeholder="Tên chủ hộ, căn hộ, SĐT hoặc CCCD"
          onChange={event => setSearch(event.target.value)} />
        <div className="ui-field">
          <label htmlFor="households-active">Trạng thái cư trú</label>
          <SelectControl id="households-active" className="ui-input" value={active}
            onChange={event => updateQuery({ active: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option>
            <option value="true">Đang cư trú</option>
            <option value="false">Đã chuyển đi</option>
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="households-sort">Sắp xếp</label>
          <SelectControl id="households-sort" className="ui-input" value={sort}
            onChange={event => updateQuery({ sort: event.target.value, page: '0' })}>
            <option value="moveInDate,desc">Ngày chuyển đến mới nhất</option>
            <option value="moveOutDate,desc">Ngày chuyển đi mới nhất</option>
            <option value="createdAt,desc">Tạo mới nhất</option>
          </SelectControl>
        </div>
        </div>
        <div className="ui-filter-actions"><ActionButton action="search" type="submit">Tìm kiếm</ActionButton><ActionButton action="clearFilters" variant="secondary" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton>
        {canManage && <ExportExcelButton onExport={exportExcel} />}</div>
      </FilterBar>}>
      <p className="household-table-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>

      <Table caption="Danh sách hộ gia đình trong tòa nhà" rows={data?.items || []} rowKey={row => row.id}
        loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)}
        columns={[
          {
            key: 'household', title: 'Chủ hộ',
            render: row => <div className="household-head">
              <span className="household-head-avatar" aria-hidden="true">{(row.representative?.fullName || '').trim().split(/\s+/).at(-1)?.charAt(0).toLocaleUpperCase('vi-VN') || 'H'}</span>
              <div><Link className="household-head-name" to={`/households/${row.id}`}>{row.representative?.fullName || 'Chưa ghi nhận chủ hộ'}</Link>
                {row.representative?.phone && <div className="muted">{row.representative.phone}</div>}
              </div>
            </div>,
          },
          { key: 'apartment', title: 'Căn hộ', render: row => <Link className="apartment-link" to={`/apartments/${row.apartment.id}`}>{row.apartment.code}</Link> },
          { key: 'memberCount', title: 'Số nhân khẩu', render: row => `${row.memberCount} người` },
          { key: 'moveInDate', title: 'Ngày chuyển vào', render: row => formatDate(row.moveInDate) },
          { key: 'moveOutDate', title: 'Ngày chuyển đi', render: row => row.moveOutDate ? formatDate(row.moveOutDate) : '—' },
          {
            key: 'active',
            title: 'Trạng thái cư trú',
            render: row => <Badge tone={row.active ? 'success' : 'neutral'}>{row.active ? 'Đang cư trú' : 'Đã chuyển đi'}</Badge>,
          },
          {
            key: 'actions',
            title: 'Thao tác',
            render: row => <RowActions>
              <Link className="household-list-action" to={`/households/${row.id}`} aria-label={`Chi tiết ${householdTitle(row)}`}><AppIcon name="eye" />Chi tiết</Link>
            </RowActions>,
          },
        ]} />

      {!loading && !error && !!data?.totalElements && <div className="household-list-pagination">
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error}
          onPageChange={next => updateQuery({ page: String(next - 1) })} sizeControl={<div className="ui-field">
          <label htmlFor="households-page-size">Mỗi trang</label>
          <SelectControl id="households-page-size" className="ui-input" value={size}
            onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
            <option value={10}>10 hộ gia đình</option>
            <option value={20}>20 hộ gia đình</option>
            <option value={50}>50 hộ gia đình</option>
          </SelectControl>
        </div>} />
      </div>}
    </DataTableCard>

    {creating && (
      <HouseholdCreateModal initialApartmentId={createForApartmentId} onClose={closeCreate}
        onCreated={created => {
          closeCreate()
          navigate(`/households/${created.id}`, { state: { notice: `Đã tiếp nhận ${householdTitle(created)} vào căn hộ ${created.apartment.code}.` } })
        }} />
    )}
  </ListPageLayout>
}
