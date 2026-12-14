import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatDate, formatDateTime } from '../../../lib/format'
import { ActionButton } from '../../../components/ui/ActionButton'
import { Modal, WarningDialog } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'

type Timing = { revision: string; actualStartedAt: string | null; dueDate: string | null; expectedEndDate: string | null; actualEndedAt: string | null; canEdit: boolean; canEditDueDate: boolean; blockedReason: string | null }
type Change = { id: string; previousEndDate: string | null; newEndDate: string; previousDueDate: string | null; newDueDate: string | null; reason: string | null; changedByName: string; changedAt: string }
type History = { items: Change[]; totalElements: number }
export function PeriodTimingDetails({ periodId, onChanged }: { periodId: string; onChanged: () => void }) {
  const [data, setData] = useState<Timing | null>(null), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const [editor, setEditor] = useState(false), [history, setHistory] = useState(false)
  useEffect(() => {
    const controller = new AbortController(); setData(null); setError('')
    api<Timing>(`/fee-periods/${periodId}/timing`, { signal: controller.signal }).then(result => { if (!controller.signal.aborted) setData(result) }).catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thời gian.') })
    return () => controller.abort()
  }, [periodId, attempt])
  return <section className="panel period-time-card"><div className="period-card-heading"><h2>Thời gian thu phí</h2><div className="period-card-actions">
    {data?.canEdit && <ActionButton action="editTime" onClick={() => setEditor(true)}>Chỉnh sửa thời gian</ActionButton>}
    <ActionButton action="history" onClick={() => setHistory(true)}>Lịch sử điều chỉnh</ActionButton>
  </div></div>
    {!data ? <PageState kind={error ? 'error' : 'loading'} title={error || 'Đang tải thời gian…'} onRetry={error ? () => setAttempt(value => value + 1) : undefined} /> : <dl className="period-summary period-time-grid">
      {(data.actualStartedAt || !data.canEditDueDate) && <div><dt>Bắt đầu thực tế</dt><dd>{formatDateTime(data.actualStartedAt)}</dd></div>}
      <div><dt>Hạn thanh toán</dt><dd>{formatDate(data.dueDate)}</dd></div>
      <div><dt>Kết thúc dự kiến</dt><dd data-testid="period-expected-end">{formatDate(data.expectedEndDate)}</dd></div>
      {data.actualEndedAt && <div><dt>Kết thúc thực tế</dt><dd>{formatDateTime(data.actualEndedAt)}</dd></div>}
    </dl>}
    {data?.blockedReason && !data.actualEndedAt && <p className="ui-hint">{data.blockedReason}</p>}
    {editor && data && <TimingEditor timing={data} periodId={periodId} onClose={() => setEditor(false)} onSaved={() => { setEditor(false); onChanged() }} />}
    {history && <TimingHistory periodId={periodId} onClose={() => setHistory(false)} />}
  </section>
}
function TimingEditor({ timing, periodId, onClose, onSaved }: { timing: Timing; periodId: string; onClose: () => void; onSaved: () => void }) {
  const [date, setDate] = useState(timing.expectedEndDate || ''), [due, setDue] = useState(timing.dueDate || ''), [reason, setReason] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({}), [error, setError] = useState(''), [busy, setBusy] = useState(false)
  const pending = useRef(false), input = useRef<HTMLInputElement>(null)
  const start = timing.actualStartedAt ? new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(timing.actualStartedAt)) : ''
  const minDate = [due, start].sort().at(-1)
  async function save(event: FormEvent) {
    event.preventDefault(); if (pending.current) return
    const next: Record<string, string> = {}
    if (!/^\d{4}-\d{2}-\d{2}$/.test(due)) next.dueDate = 'Vui lòng nhập hạn thanh toán.'
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || (minDate && date < minDate)) next.expectedEndDate = 'Ngày kết thúc không trước hạn thanh toán hoặc ngày bắt đầu thực tế.'
    setFields(next); setError(''); if (Object.keys(next).length) return
    pending.current = true; setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/fee-periods/${periodId}/timing`, { method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify({ expectedRevision: timing.revision, expectedEndDate: date, ...(timing.canEditDueDate ? { dueDate: due } : {}), reason: reason.trim() || null }) })
      onSaved()
    } catch (cause) { if (cause instanceof ApiError) setFields(cause.fieldErrors); setError(cause instanceof Error ? cause.message : 'Không cập nhật được thời gian.') }
    finally { pending.current = false; setBusy(false) }
  }
  return <Modal open title="Chỉnh sửa thời gian" busy={busy} onClose={onClose} initialFocus={input}>
    <form id="period-timing-form" onSubmit={save} noValidate aria-busy={busy}><div className="fee-form-fields">
      <Input id="period-due-date" label="Hạn thanh toán" type="date" max="9999-12-31" required value={due} readOnly={!timing.canEditDueDate} disabled={busy} error={fields.dueDate} onChange={event => setDue(event.target.value)} />
      <Input id="period-expected-end" ref={input} label="Ngày kết thúc dự kiến" type="date" min={minDate || undefined} max="9999-12-31" required value={date} disabled={busy} error={fields.expectedEndDate} onChange={event => setDate(event.target.value)} />
      <Input id="period-timing-reason" label="Lý do điều chỉnh" maxLength={500} value={reason} disabled={busy} error={fields.reason} onChange={event => setReason(event.target.value)} />
    </div>{error && <p role="alert" className="login-error">{error}</p>}<div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button><Button type="submit" busy={busy}>Lưu thời gian</Button></div></form>
  </Modal>
}
function TimingHistory({ periodId, onClose }: { periodId: string; onClose: () => void }) {
  const [data, setData] = useState<History | null>(null), [error, setError] = useState(''), [page, setPage] = useState(1), [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController(); setData(null); setError('')
    api<History>(`/fee-periods/${periodId}/timing/history?page=${page - 1}&size=10`, { signal: controller.signal }).then(result => { if (!controller.signal.aborted) setData(result) }).catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được lịch sử.') }); return () => controller.abort()
  }, [periodId, page, attempt])
  return <Modal open title="Lịch sử điều chỉnh thời gian" onClose={onClose}><div className="period-history-table">
    {!data ? <PageState kind={error ? 'error' : 'loading'} title={error || 'Đang tải lịch sử…'} onRetry={error ? () => setAttempt(value => value + 1) : undefined} /> : <><Table caption="Lịch sử điều chỉnh thời gian" rows={data.items} rowKey={item => item.id} columns={[
      { key: 'time', title: 'Thời điểm', render: item => formatDateTime(item.changedAt) },
      { key: 'actor', title: 'Người thực hiện', render: item => item.changedByName },
      { key: 'dates', title: 'Điều chỉnh', render: item => <><div>Hạn: {formatDate(item.previousDueDate)} → {formatDate(item.newDueDate)}</div><div>Kết thúc: {formatDate(item.previousEndDate)} → {formatDate(item.newEndDate)}</div></> },
      { key: 'reason', title: 'Lý do', render: item => item.reason || '—' },
    ]} />{data.totalElements > 10 && <Pagination page={page} pageSize={10} total={data.totalElements} onPageChange={setPage} />}</>}
  </div></Modal>
}
export function PeriodTimingEditor({ periodId, onClose, onSaved }: { periodId: string; onClose: () => void; onSaved: () => void }) {
  const [data, setData] = useState<Timing | null>(null), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => { const c = new AbortController(); setError(''); api<Timing>(`/fee-periods/${periodId}/timing`, { signal: c.signal }).then(result => { if (!c.signal.aborted) setData(result) }).catch((cause: unknown) => { if (!c.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thời gian.') }); return () => c.abort() }, [periodId, attempt])
  if (!data) return <Modal open title="Chỉnh sửa thời gian" onClose={onClose}><PageState kind={error ? 'error' : 'loading'} title={error || 'Đang tải thời gian…'} onRetry={error ? () => setAttempt(value => value + 1) : undefined} /></Modal>
  if (!data.canEdit) return <WarningDialog description={data.blockedReason || 'Không thể chỉnh sửa thời gian.'} onClose={onClose} />
  return <TimingEditor timing={data} periodId={periodId} onClose={onClose} onSaved={onSaved} />
}
