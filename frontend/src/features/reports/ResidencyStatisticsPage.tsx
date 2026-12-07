import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../../lib/api'
import { formatDate, formatDateTime } from '../../lib/format'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Input } from '../../components/ui/Input'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar } from '../../components/ui/ListPageLayout'
import { StatCard } from '../../components/ui/StatCard'
import { PageState } from '../../components/ui/PageState'
import { Table } from '../../components/ui/Table'
import type { ResidencyReportResponse } from './types'
import './reports.css'

const EVENT_TYPE_LABELS: Record<string, string> = {
  MOVE_IN: 'Chuyển đến',
  MOVE_OUT: 'Chuyển đi',
  TRANSFER_HOUSEHOLD: 'Chuyển hộ',
  TRANSFER_APARTMENT: 'Đổi căn hộ',
  UPDATE: 'Cập nhật nhân khẩu',
  CHANGE_REPRESENTATIVE: 'Đổi chủ hộ',
  REGISTER_RESIDENCE: 'Đăng ký cư trú',
  END_REGISTRATION: 'Kết thúc đăng ký',
}

const EVENT_TYPE_TONES: Record<string, 'neutral' | 'success' | 'warning' | 'danger' | 'info'> = {
  MOVE_IN: 'success',
  MOVE_OUT: 'danger',
  TRANSFER_HOUSEHOLD: 'warning',
  TRANSFER_APARTMENT: 'info',
  UPDATE: 'neutral',
  CHANGE_REPRESENTATIVE: 'info',
  REGISTER_RESIDENCE: 'success',
  END_REGISTRATION: 'warning',
}

export function ResidencyStatisticsPage() {
  const navigate = useNavigate()
  const [asOfInput, setAsOfInput] = useState('')
  const [fromInput, setFromInput] = useState('')
  const [toInput, setToInput] = useState('')
  const [applied, setApplied] = useState<{ asOfDate: string; fromDate: string; toDate: string }>({
    asOfDate: '',
    fromDate: '',
    toDate: '',
  })
  const [data, setData] = useState<ResidencyReportResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams()
    if (applied.asOfDate) query.set('asOfDate', applied.asOfDate)
    if (applied.fromDate) query.set('fromDate', applied.fromDate)
    if (applied.toDate) query.set('toDate', applied.toDate)
    api<ResidencyReportResponse>('/reports/residency' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) {
          setData(result)
          if (!applied.asOfDate) setAsOfInput(result.asOfDate)
          if (!applied.fromDate) setFromInput(result.fromDate)
          if (!applied.toDate) setToInput(result.toDate)
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được thống kê cư trú.')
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
    setApplied({ asOfDate: asOfInput, fromDate: fromInput, toDate: toInput })
  }

  function resetFilter() {
    setAsOfInput('')
    setFromInput('')
    setToInput('')
    setApplied({ asOfDate: '', fromDate: '', toDate: '' })
  }

  return (
    <ListPageLayout className="reports-page">
      <header className="reports-header-row">
        <div>
          <h2 className="statistics-section-heading">Thống kê cư trú</h2>
          <p className="ui-hint">Tổng hợp căn hộ đang ở/trống, hộ gia đình, nhân khẩu, đăng ký hiệu lực và biến động cư trú.</p>
        </div>
        <Link className="ui-button ui-button--secondary" to="/residence-events">
          <AppIcon name="history" /> Nhật ký biến động
        </Link>
      </header>

      <FilterBar onSubmit={submitFilter} className="panel reports-filter">
        <Input type="date" label="Hiệu lực tại ngày" value={asOfInput} onChange={e => setAsOfInput(e.target.value)} />
        <Input type="date" label="Biến động từ ngày" value={fromInput} onChange={e => setFromInput(e.target.value)} />
        <Input type="date" label="Biến động đến ngày" value={toInput} onChange={e => setToInput(e.target.value)} />
        <div className="reports-filter-actions">
          <Button type="submit" variant="primary"><AppIcon name="search" /> Áp dụng</Button>
          <Button type="button" variant="secondary" onClick={resetFilter}><AppIcon name="clearFilters" /> Mặc định</Button>
        </div>
      </FilterBar>

      {loading ? (
        <PageState kind="loading" title="Đang tải thống kê cư trú…" />
      ) : error ? (
        <PageState kind="error" title="Không tải được thống kê cư trú" description={error} onRetry={() => setAttempt(n => n + 1)} />
      ) : data && (
        <>
          <StatCardGroup label="Chỉ số cư trú hiện tại" className="reports-stat-cards">
            <StatCard
              label="Căn hộ đang ở"
              value={`${data.apartments.occupied.toLocaleString('vi-VN')} / ${data.apartments.total.toLocaleString('vi-VN')}`}
              description={`Căn hộ trống: ${data.apartments.vacant.toLocaleString('vi-VN')}`}
              tone="primary"
              icon={<AppIcon name="building" />}
              onClick={() => navigate('/apartments')}
            />
            <StatCard
              label="Hộ đang cư trú"
              value={data.residingHouseholds.toLocaleString('vi-VN')}
              description="Chưa chuyển đi (move_out_date IS NULL)"
              tone="success"
              icon={<AppIcon name="house" />}
              onClick={() => navigate('/households')}
            />
            <StatCard
              label="Nhân khẩu đang ở"
              value={data.activeResidents.toLocaleString('vi-VN')}
              description="Nhân khẩu đang hoạt động thuộc hộ đang cư trú"
              tone="primary"
              icon={<AppIcon name="people" />}
              onClick={() => navigate('/residents')}
            />
            <StatCard
              label="Đăng ký còn hiệu lực"
              value={data.registrations.totalActive.toLocaleString('vi-VN')}
              description={`Tính tại ${formatDate(data.asOfDate)}`}
              tone="neutral"
              icon={<AppIcon name="registrations" />}
              onClick={() => navigate('/residence-registrations')}
            />
          </StatCardGroup>

          <div className="reports-summary-grid">
            <section className="panel reports-summary-panel" aria-label="Phân loại đăng ký cư trú">
              <h3>Đăng ký còn hiệu lực ({formatDate(data.asOfDate)})</h3>
              <dl className="reports-summary-list">
                <div><dt>Thường trú</dt><dd>{data.registrations.permanentResidence.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Tạm trú</dt><dd>{data.registrations.temporaryResidence.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Tạm vắng</dt><dd>{data.registrations.temporaryAbsence.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Căn hộ trống hiện tại</dt><dd>{data.apartments.vacant.toLocaleString('vi-VN')}</dd></div>
              </dl>
            </section>

            <section className="panel reports-summary-panel" aria-label="Tổng hợp biến động theo loại">
              <h3>Biến động ({formatDate(data.fromDate)} – {formatDate(data.toDate)})</h3>
              <dl className="reports-summary-list">
                <div><dt>Chuyển đến / Chuyển đi</dt><dd>{data.events.moveIn.toLocaleString('vi-VN')} / {data.events.moveOut.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Chuyển hộ / Đổi căn hộ</dt><dd>{data.events.transferHousehold.toLocaleString('vi-VN')} / {data.events.transferApartment.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Đăng ký / Kết thúc đăng ký</dt><dd>{data.events.registerResidence.toLocaleString('vi-VN')} / {data.events.endRegistration.toLocaleString('vi-VN')}</dd></div>
                <div><dt>Cập nhật / Đổi chủ hộ</dt><dd>{data.events.updateInfo.toLocaleString('vi-VN')} / {data.events.changeRepresentative.toLocaleString('vi-VN')}</dd></div>
              </dl>
            </section>
          </div>

          <DataTableCard title="Biến động cư trú trong kỳ" count={data.events.totalEvents} countLabel="biến động">
            {data.recentEvents.length === 0 ? (
              <PageState kind="empty" title="Chưa có biến động nào trong khoảng thời gian này" description="Thay đổi bộ lọc ngày để xem lịch sử biến động cư trú khác." />
            ) : (
              <Table
                caption="Danh sách biến động cư trú"
                rows={data.recentEvents}
                rowKey={e => e.id}
                columns={[
                  { key: 'effectiveDate', title: 'Ngày hiệu lực', render: e => formatDate(e.effectiveDate) },
                  {
                    key: 'eventType',
                    title: 'Loại biến động',
                    render: e => <Badge tone={EVENT_TYPE_TONES[e.eventType] || 'neutral'}>{EVENT_TYPE_LABELS[e.eventType] || e.eventType}</Badge>,
                  },
                  { key: 'apartmentCode', title: 'Căn hộ', render: e => e.apartmentCode || '—' },
                  { key: 'residentName', title: 'Nhân khẩu', render: e => e.residentName || '—' },
                  { key: 'reason', title: 'Lý do', render: e => e.reason },
                  { key: 'recordedAt', title: 'Ghi nhận lúc', render: e => formatDateTime(e.recordedAt) },
                ]}
              />
            )}
          </DataTableCard>
        </>
      )}
    </ListPageLayout>
  )
}
