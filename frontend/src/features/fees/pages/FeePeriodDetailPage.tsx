import { unitLabel } from '../types'
import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { ListPageLayout, DataTableCard, RowActions } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { PageState } from '../../../components/ui/PageState'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { Toast } from '../../../components/ui/Toast'
import { PeriodPriceEditor } from '../components/PeriodPriceEditor'
import { FeePeriodEditor } from '../components/FeePeriodEditor'
import { PeriodTimingDetails } from '../components/PeriodTimingDetails'
import type { FeePeriodDetail, PeriodFeeItem, FeePeriod, StartFeePeriodResult } from '../types'
import { PERIOD_STATE_LABEL, PERIOD_STATE_TONE, PERIOD_TYPE_LABEL, PERIOD_TYPE_TONE } from '../types'
import { formatRate } from '../pricing'
import { canStartPeriod, startBlockedReason } from '../start'
import { PeriodStartDialog, PeriodStartResult } from '../components/PeriodStartDialog'
import { Tooltip } from '../../../components/ui/Tooltip'
import { PeriodPauseControl } from '../components/PeriodPauseControl'
import { PeriodUtilityReadingsSection } from '../../utility/PeriodUtilityReadingsSection'
import '../fees.css'

export function FeePeriodDetailPage() {
  const { id } = useParams(), [params] = useSearchParams()
  const backUrl = `/fee-periods${params.size ? `?${params}` : ''}`
  const [data, setData] = useState<FeePeriodDetail | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0), [metadata, setMetadata] = useState(false), [editor, setEditor] = useState<{ item: PeriodFeeItem | null } | null>(null)
  const [closing, setClosing] = useState(false), [removing, setRemoving] = useState<PeriodFeeItem | null>(null), [notice, setNotice] = useState('')
  const [starting, setStarting] = useState<FeePeriod | null>(null), [startResult, setStartResult] = useState<StartFeePeriodResult | null>(null)
  useEffect(() => { setStarting(null); setStartResult(null); setEditor(null); setClosing(false); setMetadata(false); setRemoving(null); setNotice('') }, [id])
  useEffect(() => {
    setData(null); setLoading(true); setError('')
    if (!id || !/^\d{1,19}$/.test(id)) { setError('Mã đợt thu chưa hợp lệ.'); setLoading(false); return }
    const controller = new AbortController()
    api<FeePeriodDetail>(`/fee-periods/${id}`, { signal: controller.signal }).then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được đợt thu.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])
  async function mutation(path: string, method: string) { const csrf = await api<{ headerName: string; token: string }>('/auth/csrf'); await api(path, { method, headers: { [csrf.headerName]: csrf.token }, ...(method === 'POST' ? { body: '{}' } : {}) }) }
  const editable = !!data && canStartPeriod(data.period)
  const periodType = data?.period.periodType ?? 'MONTHLY_GENERAL'
  const complete = periodType === 'UTILITY'
    ? (data?.period.utilityReadingCount ?? 0) > 0
    : periodType === 'SPECIAL'
      ? (data?.items.length ?? 0) > 0
      : !!(data?.items.some(i => i.feeCode === 'SERVICE') && data?.items.some(i => i.feeCode === 'MANAGEMENT'))
  const lockedReason = data?.period.status === 'CLOSED' ? 'Đợt thu đã kết thúc, không thể thay đổi khoản phí hoặc đơn giá.' : 'Đợt thu đã bắt đầu; khoản phí và đơn giá đã khóa để bảo toàn hóa đơn.'
  return <ListPageLayout className="period-detail-page">
    <nav className="period-breadcrumb" aria-label="Đường dẫn"><Link to={backUrl}>Đợt thu phí</Link><span>/</span><span aria-current="page">Chi tiết đợt thu</span></nav>
    <div className="period-detail-heading">
      <PageHeader title={data?.period.name || 'Chi tiết đợt thu'} actions={data ? <RowActions>{editable && <><Tooltip label={startBlockedReason(data.period) || 'Phát hành hóa đơn và bắt đầu thu phí'} disabled={!!startBlockedReason(data.period)}><ActionButton action="startPeriod" disabled={!!startBlockedReason(data.period)} onClick={() => setStarting(data.period)}>Bắt đầu thu phí</ActionButton></Tooltip><ActionButton action="edit" onClick={() => setMetadata(true)}>Chỉnh sửa</ActionButton></>}<PeriodPauseControl period={data.period} onChanged={() => setAttempt(value => value + 1)} />{['COLLECTING', 'PAUSED'].includes(data.period.displayState) && <ActionButton action="closePeriod" onClick={() => setClosing(true)}>Kết thúc đợt thu</ActionButton>}</RowActions> : undefined} />
      {data && <><div className="period-header-meta"><span>Tháng áp dụng: {data.period.displayName}</span><Badge tone={PERIOD_TYPE_TONE[periodType]}>{PERIOD_TYPE_LABEL[periodType]}</Badge><Badge tone={PERIOD_STATE_TONE[data.period.displayState]}>{PERIOD_STATE_LABEL[data.period.displayState]}</Badge><span>Ngày tạo: {formatDateTime(data.period.createdAt)}</span></div>{data.period.description && <p className="period-header-description">{data.period.description}</p>}</>}
    </div>
    {loading ? <PageState kind="loading" title="Đang tải đợt thu…" /> : error ? <PageState kind="error" title="Không tải được đợt thu" description={error} onRetry={() => setAttempt(value => value + 1)} /> : data && <>
      <PeriodTimingDetails key={`${id}-${attempt}`} periodId={data.period.id} onChanged={() => { setNotice('Đã lưu thời gian.'); setAttempt(value => value + 1) }} />
      {periodType !== 'UTILITY' && <DataTableCard title="Danh sách khoản phí áp dụng" countLabel="khoản phí" count={data.items.length} toolbar={editable ? <div className="period-price-toolbar">{!complete && <p className="ui-hint">{periodType === 'SPECIAL' ? 'Cần bổ sung ít nhất 1 khoản phí trước khi bắt đầu.' : 'Cần đủ Phí quản lý và Phí dịch vụ trước khi bắt đầu.'}</p>}<ActionButton action="addPrice" onClick={() => setEditor({ item: null })}>Bổ sung khoản phí</ActionButton></div> : <Tooltip label={lockedReason} disabled><ActionButton action="lock" disabled>Khoản phí và đơn giá đã khóa</ActionButton></Tooltip>}>
        <Table caption="Khoản phí áp dụng trong đợt thu" rows={data.items} rowKey={item => item.id} columns={[
          { key: 'name', title: 'Tên khoản phí', render: item => <>{item.feeName}{!item.feeActive && <div><Badge tone="neutral">Ngừng sử dụng</Badge></div>}</> },
          { key: 'price', title: 'Đơn giá', render: item => <span className="period-unit-price"><strong>{item.unitPrice === null ? 'Chưa nhập giá' : formatRate(item.unitPrice)}</strong> <small>{unitLabel(item.unit)}</small></span> },
          { key: 'actions', title: 'Thao tác', render: (item: PeriodFeeItem) => editable ? <RowActions><IconButton action="edit" label="Chỉnh sửa" blockedReason={!item.feeActive ? 'Loại phí đã ngừng sử dụng, không thể chỉnh sửa đơn giá.' : undefined} onClick={() => setEditor({ item })} /><IconButton action="removeFee" label="Loại bỏ khoản phí" onClick={() => setRemoving(item)} /></RowActions> : <IconButton action="lock" label="Khoản phí đã khóa" tooltipLabel={lockedReason} disabled /> },
        ]} />
      </DataTableCard>}
      {(periodType === 'UTILITY' || (data.period.utilityReadingCount ?? 0) > 0) && <PeriodUtilityReadingsSection period={data.period} onSaved={message => { setNotice(message); setAttempt(value => value + 1) }} />}
      {metadata && <FeePeriodEditor period={data.period} onClose={() => setMetadata(false)} onSaved={() => { setMetadata(false); setNotice('Đã lưu đợt thu.'); setAttempt(value => value + 1) }} />}
      {editor && <PeriodPriceEditor periodId={data.period.id} periodType={data.period.periodType} periodName={data.period.name} item={editor.item} configuredIds={data.items.map(item => item.feeTypeId)} onClose={() => setEditor(null)} onSaved={() => { setEditor(null); setNotice('Đã lưu khoản phí.'); setAttempt(value => value + 1) }} />}
    </>}
    <ConfirmDialog open={!!removing} title="Loại bỏ khoản phí" description={periodType === 'SPECIAL' ? 'Khoản phí được loại khỏi cấu hình đợt thu này; danh mục chung được giữ nguyên. Cần tối thiểu một khoản phí trước khi bắt đầu thu.' : 'Khoản phí được loại khỏi cấu hình đợt thu này; danh mục chung được giữ nguyên. Cần bổ sung lại đủ hai khoản phí trước khi bắt đầu thu.'} confirmLabel="Loại bỏ khoản phí" onClose={() => setRemoving(null)} onConfirm={async () => { if (!removing) return; await mutation(`/fee-periods/${id}/items/${removing.feeTypeId}`, 'DELETE'); setNotice('Đã loại bỏ khoản phí khỏi đợt thu.'); setAttempt(value => value + 1) }} />
    <ConfirmDialog open={closing} title="Kết thúc đợt thu" description="Sau khi kết thúc không thể chỉnh sửa thời gian, khoản phí, đơn giá hoặc phát hành thêm hóa đơn. Hóa đơn chưa thanh toán vẫn được thanh toán theo quy định; toàn bộ lịch sử được giữ nguyên." confirmLabel="Kết thúc đợt thu" onClose={() => setClosing(false)} onConfirm={async () => { await mutation(`/fee-periods/${id}/close`, 'POST'); setNotice('Đã kết thúc đợt thu.'); setAttempt(value => value + 1) }} />
    {starting && <PeriodStartDialog key={starting.id} period={starting} onClose={() => setStarting(null)} onRecheck={() => setAttempt(value => value + 1)} onStarted={result => { setStartResult(result); setAttempt(value => value + 1) }} />}
    {startResult && <PeriodStartResult result={startResult} onClose={() => setStartResult(null)} />}
    {notice && <Toast message={notice} onClose={() => setNotice('')} />}
  </ListPageLayout>
}
