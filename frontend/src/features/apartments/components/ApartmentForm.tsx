import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal, ModalForm } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { Apartment } from '../types'
import { AppIcon } from '../../../components/ui/AppIcon'
import '../apartment-form.css'

type Draft = { code: string; floor: string; area: string }
type Props = { apartment: Apartment | null; onClose: () => void; onSaved: (apartment: Apartment) => void }

export function ApartmentForm({ apartment, onClose, onSaved }: Props) {
  const [draft, setDraft] = useState<Draft>({
    code: apartment?.code || '',
    floor: apartment ? String(apartment.floor) : '',
    area: apartment?.area || '',
  })
  const [fields, setFields] = useState<Partial<Record<keyof Draft, string>>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)
  function change(field: keyof Draft, value: string) {
    setDraft(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [field]: undefined }))
    setError('')
  }
  async function save() {
    if (pending.current) return
    pending.current = true
    setBusy(true)
    setError('')
    try {
      const token = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<Apartment>(apartment ? '/apartments/' + apartment.id : '/apartments', {
        method: apartment ? 'PUT' : 'POST', headers: { [token.headerName]: token.token },
        body: JSON.stringify({ code: draft.code.trim(), floor: Number(draft.floor), area: draft.area.trim().replace(',', '.') }),
      })
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không lưu được căn hộ. Vui lòng thử lại.')
    } finally { pending.current = false; setBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    const next: Partial<Record<keyof Draft, string>> = {}
    const code = draft.code.trim()
    if (!code) next.code = 'Vui lòng nhập mã căn hộ.'
    else if (code.length > 32) next.code = 'Mã căn hộ tối đa 32 ký tự.'
    if (!/^\d+$/.test(draft.floor) || Number(draft.floor) < 1 || Number(draft.floor) > 30) next.floor = 'Tầng là số nguyên từ 1 đến 30.'
    const area = draft.area.trim().replace(',', '.')
    if (!/^\d{1,8}(?:\.\d{1,2})?$/.test(area) || Number(area) <= 0 || Number(area) > 99999999.99) next.area = 'Diện tích lớn hơn 0, tối đa 2 chữ số thập phân.'
    setFields(next)
    setError('')
    const first = (Object.keys(next) as (keyof Draft)[])[0]
    if (first) { document.getElementById('apartment-' + first)?.focus(); return }
    void save()
  }
  return (
    <Modal open title={apartment ? 'Sửa căn hộ' : 'Thêm căn hộ'} onClose={onClose} busy={busy} initialFocus={firstInput}>
      <ModalForm id="apartment-form" className="apartment-editor" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-intro">
          <span className="apartment-form-symbol" aria-hidden="true"><AppIcon name="building" /></span>
          <div><p>{apartment ? `Cập nhật căn hộ ${apartment.code}` : 'Thông tin căn hộ mới'}</p><span>Các trường có dấu * là bắt buộc.</span></div>
        </div>
        <div className="apartment-form-fields">
          <Input id="apartment-code" ref={firstInput} label="Mã căn hộ" value={draft.code} required maxLength={32}
            disabled={busy} error={fields.code} hint="Tối đa 32 ký tự." placeholder="Ví dụ: A101, 1205" onChange={event => change('code', event.target.value)} />
          <div className="apartment-form-row">
            <Input id="apartment-floor" label="Tầng" type="number" min={1} max={30} step={1}
              value={draft.floor} required disabled={busy} error={fields.floor} hint="Số nguyên từ 1 đến 30." placeholder="Ví dụ: 12" onChange={event => change('floor', event.target.value)} />
            <Input id="apartment-area" label="Diện tích (m²)" inputMode="decimal" value={draft.area} required disabled={busy}
              maxLength={11} error={fields.area} hint="Lớn hơn 0, tối đa 2 số thập phân." placeholder="Ví dụ: 70,50" onChange={event => change('area', event.target.value)} />
          </div>
          {apartment && <p className="apartment-form-note">Chỉ cập nhật mã căn hộ, tầng và diện tích. Tình trạng cư trú được quản lý theo hộ gia đình.</p>}
        </div>
        {error && <p className="apartment-form-error" role="alert">{error}</p>}
        <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang lưu…">{apartment ? 'Lưu thay đổi' : 'Thêm căn hộ'}</Button></div>
      </ModalForm>
    </Modal>
  )
}
