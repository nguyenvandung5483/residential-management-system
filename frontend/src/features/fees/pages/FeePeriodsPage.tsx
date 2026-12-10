import { useAuth } from '../../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatDate } from '../../../lib/format'
import { PageHeader } from '../../../components/ui/PageHeader'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
import { StatCard } from '../../../components/ui/StatCard'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Table } from '../../../components/ui/Table'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Pagination } from '../../../components/ui/Pagination'
import { Toast } from '../../../components/ui/Toast'
import { FeePeriodEditor } from '../components/FeePeriodEditor'
import { PeriodTimingEditor } from '../components/PeriodTimingDetails'
import type { FeePeriod, FeePeriodPage, StartFeePeriodResult } from '../types'
import { PERIOD_STATE_LABEL, PERIOD_STATE_TONE, PERIOD_TYPE_LABEL, PERIOD_TYPE_TONE } from '../types'
import { formatRate } from '../pricing'
import { canStartPeriod, startBlockedReason } from '../start'
import { PeriodStartDialog, PeriodStartResult } from '../components/PeriodStartDialog'
import { PeriodPauseControl } from '../components/PeriodPauseControl'
import '../fees.css'

type Stats = { total: number; notStarted: number; collecting: number; paused: number; ended: number }
function rate(price: string | null | undefined, state: FeePeriod['serviceFeeState'] = 'NOT_CONFIGURED', unit = 'đ/m²/tháng') { return price ? <span className="period-unit-price"><strong>{formatRate(price)}</strong> <small>{unit}</small></span> : <span className="ui-hint">{state === 'NOT_APPLICABLE' ? 'Không áp dụng' : 'Chưa thiết lập'}</span> }
export function FeePeriodsPage() {
  const { user: exportUser } = useAuth()
  const [params, setParams] = useSearchParams(), navigate = useNavigate()
  const q = params.get('q') || '', year = params.get('year') || '', month = params.get('month') || '', state = params.get('state') || '', periodType = params.get('periodType') || '', sort = params.get('sort') || 'year,desc'
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0)), size = [10, 20, 50].includes(Number(params.get('size'))) ? Number(params.get('size')) : 20
  const [search, setSearch] = useState(q), [yearInput, setYearInput] = useState(year), [filterError, setFilterError] = useState('')
  const [data, setData] = useState<FeePeriodPage | null>(null), [stats, setStats] = useState<Stats | null>(null), [statsError, setStatsError] = useState('')
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const [editor, setEditor] = useState<{ period?: FeePeriod } | null>(null), [timingId, setTimingId] = useState<string | null>(null), [notice, setNotice] = useState('')
  const [starting, setStarting] = useState<FeePeriod | null>(null), [startResult, setStartResult] = useState<StartFeePeriodResult | null>(null)
  useEffect(() => { setSearch(q); setYearInput(year) }, [q, year])
  function query(values: Record<string, string>) { setParams(current => { const next = new URLSearchParams(current); for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }; return next }) }
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('')
    const query = new URLSearchParams({ q, state, sort, page: String(page), size: String(size) }); if (year) query.set('year', year); if (month) query.set('month', month); if (periodType) query.set('periodType', periodType)
    api<FeePeriodPage>('/fee-periods?' + query, { signal: controller.signal }).then(result => {
      if (controller.signal.aborted) return
      if (page > 0 && page >= result.totalPages) { setParams(current => { const next = new URLSearchParams(current); next.set('page', String(Math.max(0, result.totalPages - 1))); return next }, { replace: true }); return }
      setData(result)
    }).catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được đợt thu phí.') }).finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, year, month, state, periodType, sort, page, size, attempt, setParams])
  useEffect(() => {
    const controller = new AbortController(); setStatsError('')
    api<Stats>('/fee-periods/statistics', { signal: controller.signal }).then(result => { if (!controller.signal.aborted) setStats(result) }).catch((cause: unknown) => { if (!controller.signal.aborted) { setStats(null); setStatsError(cause instanceof Error ? cause.message : 'Không tải được thống kê.') } })
    return () => controller.abort()
  }, [attempt])
  function filter(event: FormEvent) { event.preventDefault(); if (yearInput && (!/^\d{1,4}$/.test(yearInput) || Number(yearInput) < 1)) { setFilterError('Năm từ 1 đến 9999.'); return }; setFilterError(''); query({ q: search.trim(), year: yearInput, page: '0' }) }
  async function exportExcel() {
    const rows = await fetchAllPages<FeePeriod>(p => {
      const searchParams = new URLSearchParams({ q, state, sort, page: String(p), size: '100' })
      if (year) searchParams.set('year', year)
      if (month) searchParams.set('month', month)
      if (periodType) searchParams.set('periodType', periodType)
      return api<FeePeriodPage>('/fee-periods?' + searchParams)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng đợt thu phí', value: rows.length }, { label: 'Đang thu phí', value: rows.filter(row => row.displayState === 'COLLECTING').length }, { label: 'Đã kết thúc', value: rows.filter(row => row.displayState === 'ENDED').length }],
      reportTitle: 'Danh sách đợt thu phí',
      filters: { 'Từ khóa': q, 'Năm': year, 'Tháng': month, 'Loại đợt': periodType ? PERIOD_TYPE_LABEL[periodType as keyof typeof PERIOD_TYPE_LABEL] : 'Tất cả', 'Trạng thái': state ? PERIOD_STATE_LABEL[state as keyof typeof PERIOD_STATE_LABEL] : 'Tất cả', 'Sắp xếp': describeExcelSort(sort) },
      fileName: 'danh-sach-dot-thu-phi',
      sheetName: 'DotThuPhi',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Tên đợt thu', value: r => r.name, width: 28 },
        { header: 'Loại đợt', value: r => PERIOD_TYPE_LABEL[r.periodType ?? 'MONTHLY_GENERAL'], width: 18 },
        { header: 'Kỳ thu', value: r => `Tháng ${r.displayName}`, width: 14 },
        { header: 'Phí quản lý (đ/m²/tháng)', value: r => r.managementUnitPrice === null ? '—' : Number(r.managementUnitPrice), width: 18 },
        { header: 'Phí dịch vụ (đ/m²/tháng)', value: r => r.serviceUnitPrice === null ? '—' : Number(r.serviceUnitPrice), width: 18 },
        { header: 'Phí gửi xe máy (đ/xe/tháng)', value: r => r.motorbikeUnitPrice == null ? '—' : Number(r.motorbikeUnitPrice), width: 24 },
        { header: 'Phí gửi ô tô (đ/xe/tháng)', value: r => r.carUnitPrice == null ? '—' : Number(r.carUnitPrice), width: 24 },
        { header: 'Hạn thanh toán', value: r => r.dueDate, width: 16 },
        { header: 'Ngày kết thúc dự kiến', value: r => r.expectedEndDate, width: 20 },
        { header: 'Trạng thái', value: r => PERIOD_STATE_LABEL[r.displayState], width: 18 },
      ],
      rows,
    })
  }
  return <ListPageLayout className="periods-list-page">
    <PageHeader title="Đợt thu phí" description="Quản lý các đợt thu phí, đơn giá và thời gian thu phí của chung cư." actions={<><Button onClick={() => setEditor({})}><AppIcon name="plus" />Tạo đợt thu</Button></>} />
    <StatCardGroup className="period-statistics" label="Thống kê toàn bộ đợt thu phí">
      <StatCard label="Tổng đợt thu" value={stats ? stats.total.toLocaleString('vi-VN') : '—'} icon={<AppIcon name="calendar" />} onClick={() => query({ state: '', page: '0' })} selected={!state} />
      <StatCard label="Chưa bắt đầu" value={stats ? stats.notStarted.toLocaleString('vi-VN') : '—'} tone="neutral" icon={<AppIcon name="clock" />} onClick={() => query({ state: 'NOT_STARTED', page: '0' })} selected={state === 'NOT_STARTED'} />
      <StatCard label="Đang thu phí" value={stats ? stats.collecting.toLocaleString('vi-VN') : '—'} icon={<AppIcon name="cash" />} onClick={() => query({ state: 'COLLECTING', page: '0' })} selected={state === 'COLLECTING'} />
      <StatCard label="Tạm dừng" value={stats ? (stats.paused ?? 0).toLocaleString('vi-VN') : '—'} tone="warning" icon={<AppIcon name="pause" />} onClick={() => query({ state: 'PAUSED', page: '0' })} selected={state === 'PAUSED'} />
      <StatCard label="Đã kết thúc" value={stats ? stats.ended.toLocaleString('vi-VN') : '—'} tone="success" icon={<AppIcon name="calendarCheck" />} onClick={() => query({ state: 'ENDED', page: '0' })} selected={state === 'ENDED'} />
    </StatCardGroup>{statsError && <p role="alert" className="field-error">{statsError} <Button variant="secondary" onClick={() => setAttempt(value => value + 1)}>Thử lại</Button></p>}
    <DataTableCard
       title="Danh sách đợt thu phí" countLabel="đợt thu" count={!loading && !error && data ? data.totalElements : undefined} toolbar={<FilterBar onSubmit={filter} noValidate><div className="ui-filter-fields period-filter-fields">
      <SearchInput id="periods-search" label="Tìm kiếm" placeholder="Tên hoặc MM/YYYY" maxLength={150} value={search} onChange={event => setSearch(event.target.value)} />
      <Input id="periods-year" label="Năm" type="number" min={1} max={9999} value={yearInput} placeholder="Tất cả năm" error={filterError} onChange={event => setYearInput(event.target.value)} />
      <div className="ui-field"><label htmlFor="periods-month">Tháng</label><SelectControl id="periods-month" value={month} onChange={event => query({ month: event.target.value, page: '0' })}><option value="">Tất cả</option>{Array.from({ length: 12 }, (_, i) => <option key={i + 1} value={i + 1}>Tháng {i + 1}</option>)}</SelectControl></div>
      <div className="ui-field"><label htmlFor="periods-type">Loại đợt</label><SelectControl id="periods-type" value={periodType} onChange={event => query({ periodType: event.target.value, page: '0' })}><option value="">Tất cả loại đợt</option>{Object.entries(PERIOD_TYPE_LABEL).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</SelectControl></div>
      <div className="ui-field"><label htmlFor="periods-status">Trạng thái</label><SelectControl id="periods-status" value={state} onChange={event => query({ state: event.target.value, page: '0' })}><option value="">Tất cả trạng thái</option>{Object.entries(PERIOD_STATE_LABEL).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</SelectControl></div>
      <div className="ui-field"><label htmlFor="periods-sort">Sắp xếp</label><SelectControl id="periods-sort" value={sort} onChange={event => query({ sort: event.target.value, page: '0' })}><option value="year,desc">Mới nhất</option><option value="year,asc">Cũ nhất</option><option value="name,asc">Tên A–Z</option><option value="createdAt,desc">Mới tạo</option></SelectControl></div>
    </div><div className="ui-filter-actions"><Button type="submit">Tìm kiếm</Button><ActionButton action="clearFilters" onClick={() => { setParams({}); setSearch(''); setYearInput(''); setFilterError('') }}>Xóa bộ lọc</ActionButton><ExportExcelButton onExport={exportExcel} /></div></FilterBar>}>
      <Table caption="Danh sách đợt thu phí" rows={data?.items || []} rowKey={p => p.id} loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)} columns={[
        { key: 'name', title: 'Tên đợt thu', render: p => <><strong>{p.name}</strong><div className="ui-hint">Tháng áp dụng: {p.displayName} · <Badge tone={PERIOD_TYPE_TONE[p.periodType ?? 'MONTHLY_GENERAL']}>{PERIOD_TYPE_LABEL[p.periodType ?? 'MONTHLY_GENERAL']}</Badge></div></> },
        { key: 'management', title: 'Phí quản lý', render: p => rate(p.managementUnitPrice, p.managementFeeState) },
        { key: 'service', title: 'Phí dịch vụ', render: p => rate(p.serviceUnitPrice, p.serviceFeeState) },
        { key: 'motorbike', title: 'Phí gửi xe máy', render: p => rate(p.motorbikeUnitPrice, p.motorbikeFeeState, 'đ/xe/tháng') },
        { key: 'car', title: 'Phí gửi ô tô', render: p => rate(p.carUnitPrice, p.carFeeState, 'đ/xe/tháng') },
        { key: 'start', title: 'Hạn thanh toán', render: p => formatDate(p.dueDate) },
        { key: 'end', title: 'Ngày kết thúc dự kiến', render: p => formatDate(p.expectedEndDate) },
        { key: 'state', title: 'Trạng thái', render: p => <Badge tone={PERIOD_STATE_TONE[p.displayState]}>{PERIOD_STATE_LABEL[p.displayState]}</Badge> },
        { key: 'actions', title: 'Thao tác', render: p => <RowActions><IconButton action="statistics" label="Xem thống kê" to={`/statistics/fees?feePeriodId=${encodeURIComponent(p.id)}`} />{canStartPeriod(p) && <IconButton action="startPeriod" label="Bắt đầu thu phí" tooltipLabel={startBlockedReason(p)} disabled={!!startBlockedReason(p)} onClick={() => setStarting(p)} />}<IconButton action="view" label="Xem chi tiết" to={`/fee-periods/${p.id}${params.size ? `?${params}` : ''}`} />{p.displayState === 'NOT_STARTED' && <IconButton action="edit" label="Chỉnh sửa" onClick={() => setEditor({ period: p })} />}{['COLLECTING', 'PAUSED'].includes(p.displayState) && <IconButton action="editTime" label="Chỉnh sửa thời gian" onClick={() => setTimingId(p.id)} />}<PeriodPauseControl period={p} onChanged={() => { setAttempt(value => value + 1) }} /></RowActions> },
      ]} />
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={size} total={data.totalElements} onPageChange={next => query({ page: String(next - 1) })} sizeControl={<div className="ui-field"><label htmlFor="periods-size">Mỗi trang</label><SelectControl id="periods-size" value={size} onChange={event => query({ size: event.target.value, page: '0' })}>{[10, 20, 50].map(n => <option key={n} value={n}>{n} đợt thu</option>)}</SelectControl></div>} />}
    </DataTableCard>
    {editor && <FeePeriodEditor period={editor.period} onClose={() => setEditor(null)} onSaved={p => { setEditor(null); if (editor.period) { setNotice('Đã lưu đợt thu.'); setAttempt(value => value + 1) } else navigate(`/fee-periods/${p.id}`) }} />}
    {timingId && <PeriodTimingEditor periodId={timingId} onClose={() => setTimingId(null)} onSaved={() => { setTimingId(null); setNotice('Đã cập nhật thời gian.'); setAttempt(value => value + 1) }} />}
    {starting && <PeriodStartDialog key={starting.id} period={starting} onClose={() => setStarting(null)} onRecheck={() => setAttempt(value => value + 1)} onStarted={result => { setStartResult(result); setAttempt(value => value + 1) }} />}
    {startResult && <PeriodStartResult result={startResult} onClose={() => setStartResult(null)} />}
    {notice && <Toast message={notice} onClose={() => setNotice('')} />}
  </ListPageLayout>
}
