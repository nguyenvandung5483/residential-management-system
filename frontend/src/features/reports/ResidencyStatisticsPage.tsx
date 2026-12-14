import { ActionButton } from '../../components/ui/ActionButton'
import { useAuth } from '../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../lib/excelExport'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { ExportExcelButton } from '../../components/ui/ExportExcelButton'
import { ExportTableToolbar } from '../../components/ui/ExportTableToolbar'
import { Input } from '../../components/ui/Input'
import { Select } from '../../components/ui/Select'
import { ListPageLayout, StatCardGroup, FilterBar, SearchInput } from '../../components/ui/ListPageLayout'
import { StatCard } from '../../components/ui/StatCard'
import { PageState } from '../../components/ui/PageState'
import { ResidenceEventsList } from '../households/components/ResidenceEventsSection'
import { EVENT_TYPE_LABELS } from '../residents/types'
import type { ResidenceEventPage } from '../residents/types'
import type { ResidencyReportResponse } from './types'
import './reports.css'

export function ResidencyStatisticsPage() {
  const { user: exportUser } = useAuth()
  const navigate = useNavigate()
  const [data, setData] = useState<ResidencyReportResponse | null>(null)
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const [query, setQuery] = useState(''), [search, setSearch] = useState('')
  const [range, setRange] = useState({ fromDate: '', toDate: '' })
  const [eventType, setEventType] = useState(''), [page, setPage] = useState(0)
  const [events, setEvents] = useState<ResidenceEventPage | null>(null)
  const [eventsLoading, setEventsLoading] = useState(true), [eventsError, setEventsError] = useState('')
  const [eventsAttempt, setEventsAttempt] = useState(0)
  const { fromDate, toDate } = range
  const invalidRange = Boolean(fromDate && toDate && fromDate > toDate)
  const pageSize = 5

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    api<ResidencyReportResponse>('/reports/residency', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê cư trú.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    const timer = setTimeout(() => { setSearch(query.trim()); setPage(0) }, 300)
    return () => clearTimeout(timer)
  }, [query])

  useEffect(() => {
    if (!data || invalidRange) return
    const controller = new AbortController()
    setEventsLoading(true); setEventsError('')
    const params = new URLSearchParams({ q: search, eventType, page: String(page), size: String(pageSize), sort: 'effectiveDate,desc' })
    if (fromDate) params.set('fromDate', fromDate)
    if (toDate) params.set('toDate', toDate)
    if (!fromDate && !toDate) params.set('toDate', data.asOfDate)
    api<ResidenceEventPage>(`/residence-events?${params}`, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) { setPage(Math.max(0, result.totalPages - 1)); return }
        setEvents(result)
      })
      .catch(cause => { if (!controller.signal.aborted) setEventsError(cause instanceof Error ? cause.message : 'Không tải được biến động cư trú.') })
      .finally(() => { if (!controller.signal.aborted) setEventsLoading(false) })
    return () => controller.abort()
  }, [data, search, eventType, fromDate, toDate, page, eventsAttempt, invalidRange])

  function resetFilters() {
    setQuery(''); setSearch(''); setRange({ fromDate: '', toDate: '' }); setEventType(''); setPage(0)
  }

  async function exportExcel() {
    if (!data || invalidRange) return
    const rows = await fetchAllPages<ResidenceEventPage['items'][number]>(p => {
      const params = new URLSearchParams({ q: search, eventType, page: String(p), size: '100', sort: 'effectiveDate,desc' })
      if (fromDate) params.set('fromDate', fromDate)
      if (toDate) params.set('toDate', toDate)
      if (!fromDate && !toDate) params.set('toDate', data.asOfDate)
      return api<ResidenceEventPage>(`/residence-events?${params}`)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng biến động', value: rows.length }, { label: 'Chuyển đến', value: rows.filter(row => row.eventType === 'MOVE_IN').length }, { label: 'Chuyển đi', value: rows.filter(row => row.eventType === 'MOVE_OUT').length }],
      reportTitle: 'Thống kê biến động cư trú',
      filters: { 'Từ khóa': search, 'Loại biến động': eventType ? EVENT_TYPE_LABELS[eventType as keyof typeof EVENT_TYPE_LABELS] : 'Tất cả', 'Từ ngày': fromDate || 'Từ trước đến nay', 'Đến ngày': toDate || (!fromDate ? data.asOfDate : 'Không giới hạn'), 'Sắp xếp': describeExcelSort('effectiveDate,desc') },
      fileName: 'thong-ke-bien-dong-cu-tru',
      sheetName: 'BienDongCuTru',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Ngày hiệu lực', value: r => r.effectiveDate, width: 16 },
        { header: 'Căn hộ', value: r => r.apartmentCode || '—', width: 12 },
        { header: 'Nhân khẩu', value: r => r.residentName || 'Toàn hộ gia đình', width: 24 },
        { header: 'Loại biến động', value: r => EVENT_TYPE_LABELS[r.eventType] || r.eventType, width: 20 },
        { header: 'Chi tiết', value: r => r.reason, width: 34 },
        { header: 'Người ghi nhận', value: r => r.recordedByName, width: 22 },
      ],
      rows,
    })
  }

  return <ListPageLayout className="reports-page residency-statistics-page">
    {loading ? <PageState kind="loading" title="Đang tải thống kê cư trú…" /> : error ? <PageState kind="error" title="Không tải được thống kê cư trú" description={error} onRetry={() => setAttempt(n => n + 1)} /> : data && <>
        <FilterBar className="panel residency-events-filter statistics-filters" onSubmit={event => { event.preventDefault(); setSearch(query.trim()); setPage(0) }}>
          <SearchInput label="Tìm kiếm" fieldClassName="residency-events-search" placeholder="Tìm theo tên nhân khẩu, mã căn hộ…" value={query} onChange={event => setQuery(event.target.value)} />
          <Input label="Từ ngày" type="date" value={fromDate} max={toDate || undefined} onChange={event => { setRange(current => ({ ...current, fromDate: event.target.value })); setPage(0) }} />
          <Input label="Đến ngày" type="date" value={toDate} min={fromDate || undefined} onChange={event => { setRange(current => ({ ...current, toDate: event.target.value })); setPage(0) }} />
          <Select label="Loại biến động" fieldClassName="residency-events-type" value={eventType} onChange={event => { setEventType(event.target.value); setPage(0) }}>
            <option value="">Loại biến động</option>{Object.entries(EVENT_TYPE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </Select>
          <ActionButton action="clearFilters" type="button" variant="secondary" onClick={resetFilters}>Đặt lại</ActionButton>
        </FilterBar>
      <StatCardGroup label="Chỉ số cư trú hiện tại" className="residency-statistics-cards statistics-summary">
        <StatCard label="Căn hộ có người ở" value={data.apartments.occupied.toLocaleString('vi-VN')} icon={<AppIcon name="building" />} onClick={() => navigate('/apartments')} />
        <StatCard label="Nhân khẩu đang ở" value={data.activeResidents.toLocaleString('vi-VN')} icon={<AppIcon name="people" />} onClick={() => navigate('/residents')} />
        <StatCard label="Thường trú" value={data.registrations.permanentResidence.toLocaleString('vi-VN')} tone="success" icon={<AppIcon name="fileCheck" />} onClick={() => navigate('/residence-registrations?registrationType=PERMANENT_RESIDENCE&effectiveState=EFFECTIVE')} />
        <StatCard label="Tạm trú" value={data.registrations.temporaryResidence.toLocaleString('vi-VN')} tone="warning" icon={<AppIcon name="fileClock" />} onClick={() => navigate('/residence-registrations?registrationType=TEMPORARY_RESIDENCE&effectiveState=EFFECTIVE')} />
        <StatCard label="Tạm vắng" value={data.registrations.temporaryAbsence.toLocaleString('vi-VN')} tone="purple" icon={<AppIcon name="moveOut" />} onClick={() => navigate('/residence-registrations?registrationType=TEMPORARY_ABSENCE&effectiveState=EFFECTIVE')} />
      </StatCardGroup>
      <section className="panel residency-events-panel" aria-labelledby="residency-events-title">
        <div className="panel-heading"><h3 id="residency-events-title"><AppIcon name="history" />Biến động cư trú</h3>
        <ExportTableToolbar count={!eventsLoading && !eventsError ? events?.totalElements : undefined} countLabel="biến động"><ExportExcelButton disabled={invalidRange || eventsLoading || Boolean(eventsError)} onExport={exportExcel} /></ExportTableToolbar></div>
        {invalidRange ? <p role="alert" className="field-error">Đến ngày phải lớn hơn hoặc bằng từ ngày.</p> : <>
          <ResidenceEventsList compact showResident showApartment events={events?.items ?? []} loading={eventsLoading} error={eventsError} onRetry={() => setEventsAttempt(n => n + 1)} emptyDescription="Không có biến động cư trú phù hợp với bộ lọc." />
          {!eventsLoading && !eventsError && events && <footer className="residency-events-footer">
            <p>Hiển thị {events.totalElements ? page * pageSize + 1 : 0}–{Math.min((page + 1) * pageSize, events.totalElements)} / {events.totalElements.toLocaleString('vi-VN')} kết quả</p>
            {events.totalPages > 1 && <nav aria-label="Phân trang biến động cư trú">
              <Button variant="secondary" aria-label="Trang trước" disabled={page === 0} onClick={() => setPage(current => current - 1)}><AppIcon name="chevronLeft" /></Button>
              <span aria-current="page">{page + 1}</span>
              <Button variant="secondary" aria-label="Trang sau" disabled={page + 1 >= events.totalPages} onClick={() => setPage(current => current + 1)}><AppIcon name="chevronRight" /></Button>
            </nav>}
          </footer>}
        </>}
      </section>
    </>}
  </ListPageLayout>
}
