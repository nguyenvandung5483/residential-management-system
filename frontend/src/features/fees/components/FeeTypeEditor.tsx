import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { SelectControl } from '../../../components/ui/SelectControl'
import { FEE_CODES, FEE_LABELS, feeUnit } from '../types'
import { formatRate, parseVietnamesePrice } from '../pricing'
import type { FeeType } from '../types'

export function FeeTypeEditor({ fee, onClose, onSaved }: { fee: FeeType | null; onClose: () => void; onSaved: (fee: FeeType) => void }) {
  const [code, setCode] = useState<string>(fee?.code || '')
  const [name, setName] = useState(fee?.name || '')
  const [description, setDescription] = useState(fee?.description || '')
  const [defaultPrice, setDefaultPrice] = useState(fee?.defaultUnitPrice ? formatRate(fee.defaultUnitPrice) : '')
  const canEditPrice = !!fee && fee.calculationMethod !== 'BY_METER'
  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)
  function clear(field: string) { setFields(current => ({ ...current, [field]: '' })); setError('') }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    const next: Record<string, string> = {}
    if (!fee && !FEE_CODES.some(value => value === code)) next.code = 'Vui lòng chọn loại khoản phí được hỗ trợ.'
    if (!name.trim() || name.trim().length > 120) next.name = 'Tên khoản phí cần từ 1 đến 120 ký tự.'
    if (description.trim().length > 500) next.description = 'Mô tả tối đa 500 ký tự.'
    if (canEditPrice && defaultPrice.trim() && !parseVietnamesePrice(defaultPrice)) next.defaultUnitPrice = 'Đơn giá phải dương, tối đa 13 chữ số nguyên và 2 số lẻ.'
    setFields(next); setError('')
    if (Object.keys(next).length) { document.getElementById('fee-' + Object.keys(next)[0])?.focus(); return }
    pending.current = true; setBusy(true)
    try {
      const token = await api<{ headerName: string; token: string }>('/auth/csrf')
      const body = { name: name.trim(), description: description.trim() || null, ...(canEditPrice ? { defaultUnitPrice: defaultPrice.trim() ? parseVietnamesePrice(defaultPrice) : null } : {}) }
      const result = await api<FeeType>(fee ? `/fee-types/${fee.id}` : '/fee-types', {
        method: fee ? 'PUT' : 'POST', headers: { [token.headerName]: token.token },
        body: JSON.stringify(fee ? body : { code, ...body }),
      })
      onSaved(result)
    } catch (cause) {
      if (cause instanceof ApiError) {
        setFields(cause.fieldErrors)
        const first = Object.keys(cause.fieldErrors)[0]
        if (first) requestAnimationFrame(() => document.getElementById('fee-' + first)?.focus())
      }
      setError(cause instanceof Error ? cause.message : 'Không lưu được khoản phí. Vui lòng thử lại.')
    } finally { pending.current = false; setBusy(false) }
  }

  return <Modal open title={fee ? 'Chỉnh sửa khoản phí' : 'Thêm khoản phí'} onClose={onClose} busy={busy} initialFocus={firstInput}>
    <form id="fee-form" onSubmit={submit} noValidate aria-busy={busy}>
      <div className="fee-form-fields">
        {fee ? <Input id="fee-code" label="Mã loại phí" value={fee.code} readOnly hint="Mã loại phí không thay đổi." />
          : <div className="ui-field"><label htmlFor="fee-code">Mã loại phí <span className="ui-required">*</span></label>
            <SelectControl id="fee-code" value={code} disabled={busy} required aria-invalid={!!fields.code} aria-describedby={fields.code ? 'fee-code-error' : undefined}
              onChange={event => { setCode(event.target.value); clear('code') }}>
              <option value="">Chọn loại phí</option>{FEE_CODES.filter(value => value !== 'ELECTRICITY' && value !== 'WATER').map(value => <option key={value} value={value}>{value} — {FEE_LABELS[value]}</option>)}
            </SelectControl>{fields.code && <p className="field-error" id="fee-code-error" role="alert">{fields.code}</p>}
          </div>}
        <Input id="fee-name" ref={firstInput} label="Tên khoản phí" value={name} required maxLength={120} disabled={busy} error={fields.name}
          onChange={event => { setName(event.target.value); clear('name') }} />
        {canEditPrice && <Input id="fee-defaultUnitPrice" label="Đơn giá mặc định" inputMode="decimal" autoComplete="off" maxLength={32} disabled={busy}
          value={defaultPrice} error={fields.defaultUnitPrice} endAdornment={<span className="ui-input-adornment">{feeUnit(fee)}</span>}
          hint="Áp dụng cho đợt thu tạo mới. Để trống nếu chưa có giá mặc định. Ví dụ: 5.000 hoặc 5.000,50."
          onChange={event => { setDefaultPrice(event.target.value); clear('defaultUnitPrice') }}
          onBlur={() => { const price = parseVietnamesePrice(defaultPrice); if (price) setDefaultPrice(formatRate(price)) }} />}
        {fee?.calculationMethod === 'BY_METER' && <p className="ui-hint">Đơn giá Điện–Nước được thiết lập tại mục Biểu giá điện & nước theo từng bậc.</p>}
        <div className="ui-field"><label htmlFor="fee-description">Mô tả</label><textarea id="fee-description" className="ui-input" rows={4} maxLength={500} value={description} disabled={busy}
          aria-invalid={!!fields.description} aria-describedby={fields.description ? 'fee-description-error' : undefined}
          onChange={event => { setDescription(event.target.value); clear('description') }} />
          {fields.description && <p id="fee-description-error" className="field-error" role="alert">{fields.description}</p>}
        </div>
      </div>
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button><Button type="submit" busy={busy} busyLabel="Đang lưu…">{fee ? 'Lưu thay đổi' : 'Thêm khoản phí'}</Button></div>
    </form>
  </Modal>
}
