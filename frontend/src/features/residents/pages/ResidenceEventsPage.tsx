import { useAuth } from '../../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { Input } from '../../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, SearchInput } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { Pagination } from '../../../components/ui/Pagination'
import { Select } from '../../../components/ui/Select'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { ResidenceEventsList } from '../../households/components/ResidenceEventsSection'
import { EVENT_TYPE_LABELS } from '../types'
import type { ResidenceEvent, ResidenceEventPage, ResidenceEventType } from '../types'

const EVENT_TYPES = Object.keys(EVENT_TYPE_LABELS) as ResidenceEventType[]

export function ResidenceEventsPage() {
  const { user: exportUser } = useAuth()
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const eventType = params.get('eventType') || ''
  const fromDate = params.get('fromDate') || ''
  const toDate = params.get('toDate') || ''
  const sort = params.get('sort') || 'effectiveDate,desc'
  const page = Math.max(0, Number(params.get('page')) || 0)

  const [queryInput, setQueryInput] = useState(q)
  const [data, setData] = useState<ResidenceEventPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    const searchParams = new URLSearchParams({
      q,
      eventType,
      fromDate,
      toDate,
      sort,
      page: String(page),
      size: '20',
    })
    api<ResidenceEventPage>(`/residence-events?${searchParams}`, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          const next = new URLSearchParams(params)
          next.set('page', String(Math.max(0, result.totalPages - 1)))
          setParams(next, { replace: true })
          return
        }
        setData(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được nhật ký biến động cư trú.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, eventType, fromDate, toDate, sort, page, attempt, params, setParams])

  function updateFilters(patch: Record<string, string>) {
    const next = new URLSearchParams(params)
    for (const [k, v] of Object.entries(patch)) {
      if (v) next.set(k, v)
      else next.delete(k)
    }
    if (!('page' in patch)) next.delete('page')
    setParams(next)
  }

  const hasFilters = Boolean(q || eventType || fromDate || toDate || sort !== 'effectiveDate,desc')

  async function exportExcel() {
    const rows = await fetchAllPages<ResidenceEvent>(p => {
      const searchParams = new URLSearchParams({ q, eventType, fromDate, toDate, sort, page: String(p), size: '100' })
      return api<ResidenceEventPage>(`/residence-events?${searchParams}`)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng biến động', value: rows.length }, { label: 'Chuyển đến', value: rows.filter(row => row.eventType === 'MOVE_IN').length }, { label: 'Chuyển đi', value: rows.filter(row => row.eventType === 'MOVE_OUT').length }],
      reportTitle: 'Lịch sử biến động cư trú',
      filters: { 'Từ khóa': q, 'Loại biến động': eventType ? EVENT_TYPE_LABELS[eventType as keyof typeof EVENT_TYPE_LABELS] : 'Tất cả', 'Từ ngày': fromDate, 'Đến ngày': toDate, 'Sắp xếp': describeExcelSort(sort) },
      fileName: 'lich-su-bien-dong-cu-tru',
      sheetName: 'BienDongCuTru',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Ngày hiệu lực', value: r => r.effectiveDate, width: 16 },
        { header: 'Căn hộ', value: r => r.apartmentCode || '—', width: 12 },
        { header: 'Nhân khẩu', value: r => r.residentName || 'Toàn hộ gia đình', width: 24 },
        { header: 'Loại biến động', value: r => EVENT_TYPE_LABELS[r.eventType] || r.eventType, width: 20 },
        { header: 'Chi tiết / Lý do', value: r => r.reason, width: 34 },
        { header: 'Người ghi nhận', value: r => r.recordedByName, width: 22 },
      ],
      rows,
    })
  }

  return (
    <ListPageLayout>
      <PageHeader
        title="Lịch sử cư trú"
        description="Nhật ký toàn bộ sự kiện chuyển đến, rời hộ, đổi chủ hộ, cập nhật và đăng ký cư trú."
      />

      <DataTableCard
      exportAction={<ExportExcelButton onExport={exportExcel} />}
        title="Nhật ký biến động"
        count={!loading && !error && data ? data.totalElements : undefined}
        toolbar={
          <FilterBar onSubmit={e => { e.preventDefault(); updateFilters({ q: queryInput.trim() }) }}>
            <div className="ui-filter-fields ui-filter-fields--many">
              <SearchInput
                id="events-search"
                label="Tìm kiếm"
                placeholder="Tên cư dân, căn hộ, lý do, người ghi nhận…"
                value={queryInput}
                onChange={e => setQueryInput(e.target.value)}
              />
              <Select
                id="events-type-filter"
                label="Loại biến động"
                value={eventType}
                onChange={e => updateFilters({ eventType: e.target.value })}
              >
                <option value="">Tất cả loại</option>
                {EVENT_TYPES.map(type => (
                  <option key={type} value={type}>{EVENT_TYPE_LABELS[type]}</option>
                ))}
              </Select>
              <Input
                id="events-from-date"
                label="Từ ngày"
                type="date"
                value={fromDate}
                onChange={e => updateFilters({ fromDate: e.target.value })}
              />
              <Input
                id="events-to-date"
                label="Đến ngày"
                type="date"
                value={toDate}
                onChange={e => updateFilters({ toDate: e.target.value })}
              />
              <Select
                id="events-sort"
                label="Sắp xếp"
                value={sort}
                onChange={e => updateFilters({ sort: e.target.value })}
              >
                <option value="effectiveDate,desc">Ngày hiệu lực mới nhất</option>
                <option value="effectiveDate,asc">Ngày hiệu lực cũ nhất</option>
                <option value="recordedAt,desc">Ghi nhận gần nhất</option>
              </Select>
            </div>
            <div className="ui-filter-actions">
              <ActionButton action="search" type="submit" variant="secondary">Tìm kiếm</ActionButton>
              {hasFilters && (
                <ActionButton
                  action="clearFilters"
                  variant="secondary"
                  onClick={() => { setQueryInput(''); setParams({}) }}
                >
                  Xóa lọc
                </ActionButton>
              )}
            </div>
          </FilterBar>
        }
      >
        <ResidenceEventsList
          events={data?.items || []}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(n => n + 1)}
          showResident
          showApartment
          emptyDescription="Không tìm thấy biến động cư trú nào phù hợp với bộ lọc hiện tại."
        />
        {!loading && !error && !!data?.totalElements && (
          <Pagination
            page={page + 1}
            pageSize={20}
            total={data.totalElements}
            onPageChange={next => updateFilters({ page: String(next - 1) })}
          />
        )}
      </DataTableCard>
    </ListPageLayout>
  )
}
