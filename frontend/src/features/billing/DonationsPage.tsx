import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { IconButton } from '../../components/ui/ActionButton'
import { Input } from '../../components/ui/Input'
import { Select } from '../../components/ui/Select'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, RowActions } from '../../components/ui/ListPageLayout'
import { StatCard } from '../../components/ui/StatCard'
import { PageState } from '../../components/ui/PageState'
import { Table } from '../../components/ui/Table'
import type { DonationReportResponse } from '../reports/types'
import '../reports/reports.css'

export function DonationsPage() {
  const navigate = useNavigate()
  const [fromInput, setFromInput] = useState('')
  const [toInput, setToInput] = useState('')
  const [statusInput, setStatusInput] = useState('')
  const [applied, setApplied] = useState<{ fromDate: string; toDate: string; status: string }>({
    fromDate: '',
    toDate: '',
    status: '',
  })
  const [data, setData] = useState<DonationReportResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams()
    if (applied.fromDate) query.set('fromDate', applied.fromDate)
    if (applied.toDate) query.set('toDate', applied.toDate)
    if (applied.status) query.set('status', applied.status)
    api<DonationReportResponse>('/reports/donations' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) setData(result)
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được thống kê đóng góp.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [applied, attempt])

  function submitFilter(event: React.FormEvent) {
    event.preventDefault()
    if (fromInput && toInput && fromInput > toInput) {
      setError('Đến ngày phải lớn hơn hoặc bằng từ ngày.')
      return
    }
    setApplied({ fromDate: fromInput, toDate: toInput, status: statusInput })
  }

  function resetFilter() {
    setFromInput('')
    setToInput('')
    setStatusInput('')
    setApplied({ fromDate: '', toDate: '', status: '' })
  }

  return (
    <ListPageLayout className="reports-page">
      <header className="reports-header-row">
        <div>
          <h2 className="statistics-section-heading">Thống kê đóng góp tự nguyện</h2>
          <p className="ui-hint">Tổng thực thu, số hộ tham gia (không trùng lặp) và chi tiết theo từng đợt từ phiếu thu đóng góp.</p>
        </div>
        <Link className="ui-button ui-button--secondary" to="/donation-campaigns">
          <AppIcon name="contributions" /> Quản lý đợt đóng góp
        </Link>
      </header>

      <FilterBar onSubmit={submitFilter} className="panel reports-filter">
        <Input type="date" label="Từ ngày" value={fromInput} onChange={e => setFromInput(e.target.value)} />
        <Input type="date" label="Đến ngày" value={toInput} onChange={e => setToInput(e.target.value)} />
        <Select label="Trạng thái đợt" value={statusInput} onChange={e => setStatusInput(e.target.value)}>
          <option value="">Tất cả trạng thái</option>
          <option value="OPEN">Đang mở</option>
          <option value="CLOSED">Đã đóng</option>
        </Select>
        <div className="reports-filter-actions">
          <Button type="submit" variant="primary"><AppIcon name="search" /> Áp dụng</Button>
          <Button type="button" variant="secondary" onClick={resetFilter}><AppIcon name="clearFilters" /> Xóa lọc</Button>
        </div>
      </FilterBar>

      {loading ? (
        <PageState kind="loading" title="Đang tải thống kê đóng góp…" />
      ) : error ? (
        <PageState kind="error" title="Không tải được thống kê đóng góp" description={error} onRetry={() => setAttempt(n => n + 1)} />
      ) : data && (
        <>
          <StatCardGroup label="Tổng hợp đóng góp" className="reports-stat-cards">
            <StatCard
              label="Tổng thực thu"
              value={formatMoney(data.totalAmount)}
              description={data.fromDate || data.toDate ? `${data.fromDate ? formatDate(data.fromDate) : '…'} – ${data.toDate ? formatDate(data.toDate) : '…'}` : 'Toàn bộ thời gian'}
              tone="success"
              icon={<AppIcon name="contributions" />}
              onClick={() => navigate('/receipts?receiptType=DONATION')}
            />
            <StatCard
              label="Số hộ đã đóng góp"
              value={data.distinctHouseholdCount.toLocaleString('vi-VN')}
              description="Đếm không trùng theo hộ gia đình"
              tone="primary"
              icon={<AppIcon name="house" />}
            />
            <StatCard
              label="Số lượt phiếu thu"
              value={data.donationCount.toLocaleString('vi-VN')}
              description="Phiếu thu loại đóng góp"
              tone="primary"
              icon={<AppIcon name="wallet" />}
              onClick={() => navigate('/receipts?receiptType=DONATION')}
            />
            <StatCard
              label="Số đợt đóng góp"
              value={data.campaignCount.toLocaleString('vi-VN')}
              description="Theo bộ lọc trạng thái hiện tại"
              tone="neutral"
              icon={<AppIcon name="calendar" />}
              onClick={() => navigate('/donation-campaigns')}
            />
          </StatCardGroup>

          <DataTableCard title="Tổng hợp theo đợt đóng góp" count={data.campaigns.length} countLabel="đợt đóng góp">
            {data.campaigns.length === 0 ? (
              <PageState kind="empty" title="Chưa có đợt đóng góp nào" description="Tạo đợt đóng góp mới tại mục Đóng góp tự nguyện để bắt đầu ghi nhận." />
            ) : (
              <Table
                caption="Thống kê đóng góp từng đợt"
                rows={data.campaigns}
                rowKey={c => c.id}
                columns={[
                  { key: 'code', title: 'Mã đợt', render: c => c.code },
                  { key: 'name', title: 'Tên đợt đóng góp', render: c => c.name },
                  { key: 'window', title: 'Thời gian', render: c => `${formatDate(c.startsOn)} – ${formatDate(c.endsOn)}` },
                  {
                    key: 'status',
                    title: 'Trạng thái',
                    render: c => <Badge tone={c.status === 'OPEN' ? 'success' : 'neutral'}>{c.status === 'OPEN' ? 'Đang mở' : 'Đã đóng'}</Badge>,
                  },
                  { key: 'households', title: 'Số hộ', align: 'right', render: c => c.distinctHouseholdCount.toLocaleString('vi-VN') },
                  { key: 'donations', title: 'Số phiếu', align: 'right', render: c => c.donationCount.toLocaleString('vi-VN') },
                  { key: 'totalAmount', title: 'Thực thu', align: 'right', render: c => <strong className="reports-money">{formatMoney(c.totalAmount)}</strong> },
                  {
                    key: 'actions',
                    title: 'Phiếu thu',
                    render: c => (
                      <RowActions>
                        <IconButton
                          action="view"
                          label="Xem phiếu thu của đợt"
                          tooltipLabel="Xem phiếu thu đóng góp của đợt này"
                          to={`/receipts?receiptType=DONATION&donationCampaignId=${c.id}`}
                        />
                      </RowActions>
                    ),
                  },
                ]}
              />
            )}
          </DataTableCard>
        </>
      )}
    </ListPageLayout>
  )
}
