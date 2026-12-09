import { useEffect, useState } from 'react'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Button } from '../../../components/ui/Button'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { Input } from '../../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, SearchInput } from '../../../components/ui/ListPageLayout'
import { Select } from '../../../components/ui/Select'
import { Table } from '../../../components/ui/Table'
import { api } from '../../../lib/api'
import { formatDate, formatDateTime, formatMoney } from '../../../lib/format'
import type { DonationCampaignReportRow, DonationReportResponse } from '../../reports/types'
import type { ReceiptPage } from '../types'

type Props = {
  campaignId: string
  campaignName: string
  data: ReceiptPage | null
  loading: boolean
  error: string
  onRetry: () => void
  query: string
  setQuery: (value: string) => void
  fromDate: string
  toDate: string
  dateError: string
  paymentMethod: string
  sort: string
  page: number
  size: number
  updateFilters: (patch: Record<string, string>) => void
  onView: (id: string) => void
  onExport?: () => Promise<void>
}

export function DonationReceiptsView({ campaignId, campaignName, data, loading, error, onRetry, query, setQuery, fromDate, toDate, dateError, paymentMethod, sort, page, size, updateFilters, onView, onExport }: Props) {
  const [summary, setSummary] = useState<DonationCampaignReportRow | null>(null)
  const [summaryError, setSummaryError] = useState('')
  const [summaryAttempt, setSummaryAttempt] = useState(0)
  const [customDates, setCustomDates] = useState(false)
  useEffect(() => {
    const controller = new AbortController()
    setSummary(null)
    setSummaryError('')
    api<DonationReportResponse>('/reports/donations', { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) {
          const campaign = result.campaigns.find(row => String(row.id) === campaignId)
          setSummary(campaign ?? null)
          if (!campaign) setSummaryError('Không tìm thấy thông tin đợt đóng góp.')
        }
      })
      .catch(cause => { if (!controller.signal.aborted) setSummaryError(cause instanceof Error ? cause.message : 'Không tải được tổng quan đợt đóng góp.') })
    return () => controller.abort()
  }, [campaignId, summaryAttempt])

  const pages = Math.max(1, data?.totalPages ?? 1)
  const currentPage = Math.min(page + 1, pages)
  const total = data?.totalElements ?? 0
  const first = total ? page * size + 1 : 0
  const last = Math.min((page + 1) * size, total)
  const pageNumbers = Array.from(new Set([1, ...Array.from({ length: 3 }, (_, i) => currentPage - 1 + i), pages])).filter(value => value >= 1 && value <= pages).sort((a, b) => a - b)
  const timeValue = customDates ? 'custom' : fromDate || toDate ? 'selected' : ''

  return <ListPageLayout className="receipts-list-page donation-receipts-page">
    <header className="donation-receipts-heading">
      <AppIcon name="contributions" />
      <div><h1>Danh sách lượt ủng hộ</h1><p>Theo dõi các lượt ủng hộ đã được xác nhận trong đợt đóng góp.</p></div>
    </header>
    <section className="panel donation-receipts-summary" aria-label="Tổng quan đợt đóng góp" aria-busy={!summary && !summaryError}>
      <div className="donation-receipts-art" aria-hidden="true"><AppIcon name="contributions" /></div>
      <div className="donation-receipts-campaign">
        <h2>{summary?.name || campaignName || `Đợt đóng góp #${campaignId}`}</h2>
        <p><AppIcon name="calendar" />{summary ? `${formatDate(summary.startsOn)} – ${formatDate(summary.endsOn)}` : summaryError ? 'Thông tin đợt đóng góp chưa có sẵn' : 'Đang tải thông tin đợt đóng góp…'}</p>
        {summary && <span className={`donation-receipts-status ${summary.status === 'OPEN' ? 'is-open' : ''}`}><span />{summary.status === 'OPEN' ? 'Đang hoạt động' : 'Đã kết thúc'}</span>}
        {summaryError && <div className="donation-receipts-summary-error" role="alert">{summaryError}<Button variant="ghost" onClick={() => setSummaryAttempt(n => n + 1)}>Thử lại</Button></div>}
      </div>
      <div className="donation-receipts-metric"><AppIcon name="cash" /><span>Tổng tiền ủng hộ</span><strong className="is-money">{summary ? formatMoney(summary.totalAmount) : '—'}</strong></div>
      <div className="donation-receipts-metric"><AppIcon name="people" /><span>Số lượt ủng hộ</span><strong>{summary ? summary.donationCount.toLocaleString('vi-VN') : '—'}</strong></div>
      <div className="donation-receipts-metric"><AppIcon name="house" /><span>Số hộ tham gia</span><strong>{summary ? summary.distinctHouseholdCount.toLocaleString('vi-VN') : '—'}</strong></div>
    </section>
    <DataTableCard exportAction={onExport && <ExportExcelButton disabled={Boolean(dateError)} onExport={onExport} />} title="Danh sách lượt ủng hộ" count={!loading && !error && data ? total : undefined} countLabel="lượt ủng hộ" className="donation-receipts-card" toolbar={
      <FilterBar className="donation-receipts-filters" onSubmit={event => { event.preventDefault(); updateFilters({ q: query.trim() }) }}>
        <SearchInput id="donation-receipts-search" label="Tìm kiếm" placeholder="Tìm mã phiếu, căn hộ, người ủng hộ…" value={query} maxLength={120} onChange={event => setQuery(event.target.value)} onBlur={() => updateFilters({ q: query.trim() })} />
        <div className="donation-receipts-select"><AppIcon name="calendar" /><Select label="Thời gian" value={timeValue} onChange={event => { setCustomDates(event.target.value === 'custom'); if (!event.target.value) updateFilters({ fromDate: '', toDate: '' }) }}><option value="">Toàn bộ thời gian</option>{(fromDate || toDate) && <option value="selected" disabled>{fromDate ? formatDate(fromDate) : 'Từ đầu'} – {toDate ? formatDate(toDate) : 'Hiện tại'}</option>}<option value="custom">Khoảng thời gian</option></Select></div>
        <div className="donation-receipts-select"><AppIcon name="wallet" /><Select label="Phương thức" value={paymentMethod} onChange={event => updateFilters({ paymentMethod: event.target.value })}><option value="">Phương thức</option><option value="QR">Chuyển khoản</option><option value="CASH">Tiền mặt</option></Select></div>
        <div className="donation-receipts-select"><AppIcon name="reconciliation" /><Select label="Sắp xếp" value={sort} onChange={event => updateFilters({ sort: event.target.value })}><option value="paidAt,desc">Mới nhất</option><option value="paidAt,asc">Cũ nhất</option><option value="amount,desc">Số tiền giảm dần</option><option value="amount,asc">Số tiền tăng dần</option></Select></div>
        <Button variant="secondary" onClick={() => { setQuery(''); setCustomDates(false); updateFilters({ q: '', fromDate: '', toDate: '', paymentMethod: '', sort: '', householdId: '', receiptType: 'DONATION' }) }}><AppIcon name="clearFilters" />Xóa bộ lọc</Button>
        {(customDates || dateError) && <div className="donation-receipts-date-range"><Input label="Từ ngày" type="date" value={fromDate} onChange={event => updateFilters({ fromDate: event.target.value })} /><Input label="Đến ngày" type="date" value={toDate} error={dateError} onChange={event => updateFilters({ toDate: event.target.value })} /></div>}
      </FilterBar>
    }>
      <Table caption="Danh sách lượt ủng hộ đã xác nhận" rows={data?.items ?? []} rowKey={row => row.id} loading={loading} error={error} onRetry={onRetry} columns={[
        { key: 'code', title: 'Mã phiếu', render: row => <button type="button" className="donation-receipt-code" onClick={() => onView(row.id)}>{row.receiptCode}</button> },
        { key: 'payer', title: 'Người ủng hộ', render: row => <span className="donation-receipt-inline"><AppIcon name="profile" />{row.payerName}</span> },
        { key: 'apartment', title: 'Căn hộ', render: row => row.apartmentCode },
        { key: 'method', title: 'Phương thức', render: row => <span className={`donation-receipt-method method-${row.paymentMethod.toLowerCase()}`}><AppIcon name={row.paymentMethod === 'CASH' ? 'cash' : 'building'} />{row.paymentMethod === 'CASH' ? 'Tiền mặt' : 'Chuyển khoản'}</span> },
        { key: 'time', title: 'Thời gian ủng hộ', render: row => <span className="donation-receipt-inline"><AppIcon name="calendar" />{formatDateTime(row.paidAt)}</span> },
        { key: 'amount', title: 'Số tiền', align: 'right', render: row => <strong className="receipt-amount-cell">{formatMoney(row.amount)}</strong> },
        { key: 'actions', title: 'Thao tác', render: row => <Button variant="secondary" className="donation-receipt-view" aria-label={`Xem phiếu thu ${row.receiptCode}`} onClick={() => onView(row.id)}><AppIcon name="eye" /></Button> },
      ]} />
      {!loading && !error && data && <footer className="donation-receipts-footer"><span>Hiển thị {first} – {last} trên {total.toLocaleString('vi-VN')} lượt ủng hộ</span><nav aria-label="Phân trang lượt ủng hộ">
        <Button variant="secondary" disabled={currentPage === 1} aria-label="Trang trước" onClick={() => updateFilters({ page: String(page - 1) })}><AppIcon name="chevronLeft" /></Button>
        {pageNumbers.map((number, index) => <span className="donation-receipts-page-item" key={number}>{index > 0 && number - pageNumbers[index - 1] > 1 && <span>…</span>}<Button variant={number === currentPage ? 'primary' : 'secondary'} aria-current={number === currentPage ? 'page' : undefined} onClick={() => updateFilters({ page: String(number - 1) })}>{number}</Button></span>)}
        <Button variant="secondary" disabled={currentPage === pages} aria-label="Trang sau" onClick={() => updateFilters({ page: String(page + 1) })}><AppIcon name="chevronRight" /></Button>
      </nav></footer>}
    </DataTableCard>
  </ListPageLayout>
}
