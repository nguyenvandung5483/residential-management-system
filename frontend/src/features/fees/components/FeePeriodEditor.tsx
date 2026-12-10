import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Button } from '../../../components/ui/Button'
import type { FeePeriod, FeePeriodType } from '../types'
import { PERIOD_TYPE_OPTION_LABEL } from '../types'

function suggestName(type: FeePeriodType, m: string, y: string) {
  const mm = m.padStart(2, '0')
  if (type === 'UTILITY') return `Thu tiền Điện – Nước tháng ${mm}/${y}`
  if (type === 'SPECIAL') return `Đợt thu riêng tháng ${mm}/${y}`
  return `Thu phí chung cư tháng ${mm}/${y}`
}

export function FeePeriodEditor({ period, onClose, onSaved }: { period?: FeePeriod; onClose: () => void; onSaved: (period: FeePeriod) => void }) {
  const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit' }).formatToParts(new Date())
  const previous = new Date(Date.UTC(Number(today.find(p => p.type === 'year')?.value), Number(today.find(p => p.type === 'month')?.value) - 2, 1))
  const [periodType, setPeriodType] = useState<FeePeriodType>(period?.periodType || 'MONTHLY_GENERAL')
  const [year, setYear] = useState(String(period?.year || previous.getUTCFullYear()))
  const [month, setMonth] = useState(String(period?.month || previous.getUTCMonth() + 1))
  const [name, setName] = useState(period?.name || suggestName(periodType, month, year)), [description, setDescription] = useState(period?.description || '')
  const [dueDate, setDueDate] = useState(''), [endDate, setEndDate] = useState('')
  const custom = useRef(!!period)
  const [fields, setFields] = useState<Record<string, string>>({}), [error, setError] = useState(''), [busy, setBusy] = useState(false)
  const pending = useRef(false), first = useRef<HTMLInputElement>(null)
  const collectionFrom = periodType === 'MONTHLY_GENERAL' && /^\d{1,4}$/.test(year) && Number(month) >= 1 && Number(month) <= 12
    ? `${String(Number(year) + (Number(month) === 12 ? 1 : 0)).padStart(4, '0')}-${String(Number(month) % 12 + 1).padStart(2, '0')}-01` : undefined
  function calendar(m: string, y: string, nextType: FeePeriodType = periodType) {
    setPeriodType(nextType); setMonth(m); setYear(y)
    if (!custom.current) setName(suggestName(nextType, m, y))
  }
  async function save(event: FormEvent) {
    event.preventDefault(); if (pending.current) return
    const next: Record<string, string> = {}
    if (!/^\d{1,4}$/.test(year) || Number(year) < 1) next.year = 'Năm từ 1 đến 9999.'
    if (!/^\d+$/.test(month) || Number(month) < 1 || Number(month) > 12) next.month = 'Tháng từ 1 đến 12.'
    if (!name.trim() || name.length > 150) next.name = 'Tên đợt thu bắt buộc, tối đa 150 ký tự.'
    if (description.length > 500) next.description = 'Mô tả tối đa 500 ký tự.'
    if (!period) {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(dueDate)) next.dueDate = 'Vui lòng nhập hạn thanh toán.'
      else if (collectionFrom && dueDate < collectionFrom) next.dueDate = 'Hạn thanh toán phải sau tháng sử dụng dịch vụ.'
      if (!/^\d{4}-\d{2}-\d{2}$/.test(endDate) || (dueDate && endDate < dueDate)) next.expectedEndDate = 'Ngày kết thúc dự kiến không trước hạn thanh toán.'
    }
    setFields(next); setError('')
    if (Object.keys(next).length) { document.getElementById('period-' + Object.keys(next)[0])?.focus(); return }
    pending.current = true; setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const body = { name: name.trim(), description: description.trim() || null, ...(!period ? { year: Number(year), month: Number(month), dueDate, expectedEndDate: endDate, periodType } : {}) }
      onSaved(await api<FeePeriod>(period ? `/fee-periods/${period.id}` : '/fee-periods', { method: period ? 'PUT' : 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(body) }))
    } catch (cause) { if (cause instanceof ApiError) setFields(cause.fieldErrors); setError(cause instanceof Error ? cause.message : 'Không lưu được đợt thu.') }
    finally { pending.current = false; setBusy(false) }
  }
  return <Modal open title={period ? 'Chỉnh sửa đợt thu' : 'Tạo đợt thu'} onClose={onClose} busy={busy} initialFocus={first}>
    <form id="period-form" onSubmit={save} noValidate aria-busy={busy}><div className="fee-form-fields">
      <div className="ui-field"><label htmlFor="period-type">Loại đợt thu <span className="ui-required">*</span></label>
        <SelectControl id="period-type" value={periodType} disabled={busy || !!period} onChange={event => calendar(month, year, event.target.value as FeePeriodType)}>
          {(Object.keys(PERIOD_TYPE_OPTION_LABEL) as FeePeriodType[]).map(key => <option key={key} value={key}>{PERIOD_TYPE_OPTION_LABEL[key]}</option>)}
        </SelectControl>
      </div>
      <Input id="period-year" label="Năm áp dụng" type="number" min={1} max={9999} required value={year} readOnly={!!period} disabled={busy} error={fields.year} onChange={event => calendar(month, event.target.value)} />
      <div className="ui-field"><label htmlFor="period-month">Tháng áp dụng <span className="ui-required">*</span></label><SelectControl id="period-month" value={month} disabled={busy || !!period} aria-invalid={!!fields.month} onChange={event => calendar(event.target.value, year)}>
        {Array.from({ length: 12 }, (_, i) => <option key={i + 1} value={i + 1}>Tháng {i + 1}</option>)}</SelectControl>{fields.month && <p id="period-month-error" role="alert" className="field-error">{fields.month}</p>}</div>
      <p className="ui-hint">{periodType === 'MONTHLY_GENERAL'
        ? 'Mỗi tháng chỉ có 1 đợt thu tổng hợp (Quản lý, Dịch vụ, Gửi xe), hạn thanh toán sau khi hết tháng sử dụng.'
        : 'Có thể tạo nhiều đợt thu Điện – Nước hoặc đợt thu riêng (Wifi, Bảo trì...) trong cùng một tháng và bắt đầu thu ngay.'}</p>
      <Input id="period-name" ref={first} label="Tên đợt thu" required maxLength={150} value={name} disabled={busy} error={fields.name} onChange={event => { custom.current = true; setName(event.target.value); setFields(current => ({ ...current, name: '' })) }} />
      <Input id="period-description" label="Mô tả" maxLength={500} value={description} disabled={busy} error={fields.description} onChange={event => setDescription(event.target.value)} />
      {!period && <><Input id="period-dueDate" label="Hạn thanh toán" type="date" min={collectionFrom} max="9999-12-31" required value={dueDate} disabled={busy} error={fields.dueDate} onChange={event => setDueDate(event.target.value)} />
        <Input id="period-expectedEndDate" label="Ngày kết thúc dự kiến" type="date" min={dueDate || undefined} max="9999-12-31" required value={endDate} disabled={busy} error={fields.expectedEndDate} onChange={event => setEndDate(event.target.value)} /></>}
    </div>{error && <p role="alert" className="login-error">{error}</p>}<div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button><Button type="submit" busy={busy}>{period ? 'Lưu đợt thu' : 'Tạo đợt thu'}</Button></div></form>
  </Modal>
}
