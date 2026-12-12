import { useAuth } from '../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import { api } from '../../lib/api'
import { exportToExcel } from '../../lib/excelExport'
import { formatMoney } from '../../lib/format'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { ExportExcelButton } from '../../components/ui/ExportExcelButton'
import { ExportTableToolbar } from '../../components/ui/ExportTableToolbar'
import { Select } from '../../components/ui/Select'
import { ListPageLayout, StatCardGroup, FilterBar } from '../../components/ui/ListPageLayout'
import { StatCard } from '../../components/ui/StatCard'
import { PageState } from '../../components/ui/PageState'
import { ActionButton, IconButton  } from '../../components/ui/ActionButton'
import { moneyChartScale } from '../invoice-statistics/chartScale'
import type { DonationReportResponse } from '../reports/types'
import './donation-statistics.css'

export function DonationsPage() {
  const { user: exportUser } = useAuth()
  const [year, setYear] = useState(String(new Date().getFullYear()))
  const [campaignId, setCampaignId] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(1)
  const [data, setData] = useState<DonationReportResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams()
    if (year) { query.set('fromDate', `${year}-01-01`); query.set('toDate', `${year}-12-31`) }
    api<DonationReportResponse>('/reports/donations' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê đóng góp.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [year, attempt])
  const campaigns = data?.campaigns.filter(row => (!campaignId || row.id === campaignId) && (!status || row.status === status)) ?? []
  const pageCount = Math.max(1, Math.ceil(campaigns.length / 5))
  const currentPage = Math.min(page, pageCount)
  const visibleCampaigns = campaigns.slice((currentPage - 1) * 5, currentPage * 5)
  const chartScale = moneyChartScale(campaigns.map(row => Number(row.totalAmount)))
  const totalAmount = campaigns.reduce((sum, row) => sum + BigInt(row.totalAmount.split('.')[0]), 0n).toString()
  const donationCount = campaigns.reduce((sum, row) => sum + row.donationCount, 0)
  const currentYear = new Date().getFullYear()
  const firstYear = Math.min(currentYear, ...(data?.campaigns.map(row => Number(row.startsOn.slice(0, 4))) ?? []))
  const lastYear = Math.max(currentYear, ...(data?.campaigns.map(row => Number(row.endsOn.slice(0, 4))) ?? []))
  const years = Array.from({ length: lastYear - firstYear + 1 }, (_, index) => lastYear - index)
  function donationListUrl(id: string, name: string) {
    const params = new URLSearchParams({ receiptType: 'DONATION', donationCampaignId: id, campaignName: name })
    if (year) {
      params.set('fromDate', `${year}-01-01`)
      params.set('toDate', `${year}-12-31`)
    }
    return `/receipts?${params}`
  }
  function exportExcel() {
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng đợt đóng góp', value: campaigns.length }, { label: 'Tổng lượt ủng hộ', value: campaigns.reduce((sum, row) => sum + row.donationCount, 0) }, { label: 'Tổng tiền quyên góp', value: campaigns.reduce((sum, row) => sum + Number(row.totalAmount), 0), type: 'money' }],
      reportTitle: 'Thống kê quyên góp',
      filters: { 'Năm': year || 'Tất cả', 'Đợt đóng góp': campaignId ? data?.campaigns.find(item => item.id === campaignId)?.name || 'Đã chọn đợt đóng góp' : 'Tất cả', 'Trạng thái': status === 'OPEN' ? 'Đang hoạt động' : status === 'CLOSED' ? 'Đã kết thúc' : 'Tất cả', 'Sắp xếp': 'Theo danh sách đợt đóng góp' },
      fileName: 'Thong_ke_quyen_gop',
      sheetName: 'ThongKeQuyenGop',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Tên đợt đóng góp', value: r => r.name, width: 32 },
        { header: 'Từ ngày', value: r => r.startsOn, width: 14 },
        { header: 'Đến ngày', value: r => r.endsOn, width: 14 },
        { header: 'Trạng thái', value: r => (r.status === 'OPEN' ? 'Đang hoạt động' : 'Đã kết thúc'), width: 16 },
        { header: 'Số hộ đóng góp', value: r => r.distinctHouseholdCount, width: 16 },
        { header: 'Số lượt ủng hộ', value: r => r.donationCount, width: 16 },
        { header: 'Tổng số tiền (VND)', value: r => Number(r.totalAmount), width: 20 },
      ],
      rows: campaigns,
    })
  }
  return <ListPageLayout className="donation-statistics">
    <FilterBar onSubmit={event => event.preventDefault()} className="panel donation-statistics-filter statistics-filters">
      <Select label="Năm" value={year} onChange={event => { setYear(event.target.value); setPage(1) }}><option value="">Tất cả các năm</option>{years.map(value => <option key={value} value={value}>{value}</option>)}</Select>
      <Select label="Đợt đóng góp" value={campaignId} onChange={event => { setCampaignId(event.target.value); setPage(1) }}><option value="">Tất cả các đợt</option>{data?.campaigns.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}</Select>
      <Select label="Trạng thái" value={status} onChange={event => { setStatus(event.target.value); setPage(1) }}><option value="">Tất cả trạng thái</option><option value="OPEN">Đang hoạt động</option><option value="CLOSED">Đã kết thúc</option></Select>
      <ActionButton action="clearFilters" type="button" variant="secondary" onClick={() => { setYear(String(new Date().getFullYear())); setCampaignId(''); setStatus(''); setPage(1) }}>Đặt lại</ActionButton>
    </FilterBar>
    {loading ? <PageState kind="loading" title="Đang tải thống kê đóng góp…" /> : error ? <PageState kind="error" title="Không tải được thống kê đóng góp" description={error} onRetry={() => setAttempt(n => n + 1)} /> : data && <>
      <StatCardGroup label="Tổng hợp đóng góp" className="donation-statistics-cards statistics-summary">
        <StatCard label="Tổng tiền quyên góp" value={formatMoney(totalAmount)} tone="success" icon={<AppIcon name="wallet" />} />
        <StatCard label="Số lượt ủng hộ" value={donationCount.toLocaleString('vi-VN')} tone="primary" icon={<AppIcon name="contributions" />} />
        <StatCard label="Tổng số đợt" value={campaigns.length.toLocaleString('vi-VN')} tone="purple" icon={<AppIcon name="flag" />} />
        <StatCard label="Đợt đang hoạt động" value={campaigns.filter(row => row.status === 'OPEN').length.toLocaleString('vi-VN')} tone="teal" icon={<AppIcon name="calendarCheck" />} />
      </StatCardGroup>
      <div className="donation-statistics-details">
      <section className="panel donation-statistics-chart" aria-labelledby="donation-chart-title">
        <h3 id="donation-chart-title"><AppIcon name="statistics" />Tiền quyên góp theo từng đợt</h3>
        <p>Đơn vị: {chartScale.unit}</p>
        {campaigns.length ? <div className="donation-chart-scroll"><div className="donation-chart" style={{ minWidth: Math.max(320, campaigns.length * 100) }}>
          <div className="donation-chart-axis" aria-hidden="true">{chartScale.ticks.map(value => <span key={value}>{chartScale.format(value)}</span>)}</div>
          <div className="donation-chart-plot">
            <div className="donation-chart-grid" aria-hidden="true">{chartScale.ticks.map(value => <span key={value} />)}</div>
            <div className="donation-chart-bars">{campaigns.map(row => <div className="donation-chart-column" key={row.id}>
              <div className="donation-chart-track"><div className="donation-chart-bar" role="img" aria-label={`${row.name}: ${formatMoney(row.totalAmount)}`} style={{ height: `${Number(row.totalAmount) / chartScale.ceiling * 100}%` }}><span title={formatMoney(row.totalAmount)}>{chartScale.format(Number(row.totalAmount))}</span></div></div>
              <span className="donation-chart-label">{row.name}</span>
            </div>)}</div>
          </div>
        </div></div> : <PageState kind="empty" title="Chưa có dữ liệu quyên góp" />}
      </section>
      <section className="panel donation-statistics-table" aria-labelledby="donation-table-title">
        <div className="panel-heading"><h3 id="donation-table-title"><AppIcon name="invoice" />Thống kê theo đợt đóng góp</h3>
        <ExportTableToolbar count={campaigns.length} countLabel="đợt đóng góp"><ExportExcelButton disabled={loading || Boolean(error)} onExport={exportExcel} /></ExportTableToolbar></div>
        <div className="ui-table-region" role="region" aria-label="Thống kê theo đợt đóng góp" tabIndex={0}>
          <table className="ui-table"><caption>Thống kê theo đợt đóng góp</caption>
            <thead><tr><th scope="col">STT</th><th scope="col">Tên đợt đóng góp</th><th scope="col">Trạng thái</th><th scope="col">Lượt ủng hộ</th><th scope="col">Tổng số tiền</th><th scope="col" className="donation-statistics-actions">Chi tiết</th></tr></thead>
            <tbody>{visibleCampaigns.map((row, index) => <tr key={row.id}>
              <td>{(currentPage - 1) * 5 + index + 1}</td>
              <td>{row.name}</td>
              <td><span className={`donation-status donation-status--${row.status.toLowerCase()}`}>{row.status === 'OPEN' ? 'Đang hoạt động' : 'Đã kết thúc'}</span></td>
              <td>{row.donationCount.toLocaleString('vi-VN')}</td>
              <td>{formatMoney(row.totalAmount)}</td>
              <td className="donation-statistics-actions">
                <div className="donation-statistics-action-content">
                  <IconButton action="view" label={`Xem danh sách ủng hộ: ${row.name}`} tooltipLabel="Xem danh sách ủng hộ" to={donationListUrl(row.id, row.name)} />
                </div>
              </td>
            </tr>)}
              {!campaigns.length && <tr><td colSpan={6}><PageState kind="empty" title="Chưa có đợt đóng góp" description="Không có dữ liệu phù hợp với bộ lọc đã chọn." /></td></tr>}
            </tbody>
          </table>
        </div>
        <div className="donation-statistics-footer"><p className="donation-statistics-count">Hiển thị {visibleCampaigns.length.toLocaleString('vi-VN')} đợt đóng góp</p>
          {pageCount > 1 && <nav aria-label="Phân trang đợt đóng góp"><Button variant="secondary" aria-label="Trang trước" disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}><AppIcon name="chevronLeft" /></Button><span aria-current="page">{currentPage}</span><Button variant="secondary" aria-label="Trang sau" disabled={currentPage === pageCount} onClick={() => setPage(currentPage + 1)}><AppIcon name="chevronRight" /></Button></nav>}
        </div>
      </section>
      </div>
    </>}
  </ListPageLayout>
}

