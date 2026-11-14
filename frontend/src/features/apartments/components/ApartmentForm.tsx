import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal, ConfirmDialog } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { Apartment, OwnerAccount } from '../types'

type Draft = { code: string; floor: string; area: string; status: 'ACTIVE' | 'INACTIVE'; payerName: string; payerPhone: string; payerAddress: string }
type Props = { apartment: Apartment | null; onClose: () => void; onSaved: (apartment: Apartment) => void }

export function ApartmentForm({ apartment, onClose, onSaved }: Props) {
  const [draft, setDraft] = useState<Draft>({ code: apartment?.code || '', floor: apartment ? String(apartment.floor) : '',
    area: apartment?.area || '', status: apartment?.status || 'ACTIVE', payerName: apartment?.payerName || '',
    payerPhone: apartment?.payerPhone || '', payerAddress: apartment?.payerAddress || '' })
  const [fields, setFields] = useState<Partial<Record<keyof Draft, string>>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [ownerSearch, setOwnerSearch] = useState('')
  const [owners, setOwners] = useState<OwnerAccount[]>([])
  const [selectedOwner, setSelectedOwner] = useState<OwnerAccount | null>(null)
  const [searchBusy, setSearchBusy] = useState(false)
  async function findOwners() {
    setSearchBusy(true); setError('')
    try { setOwners((await api<{ items: OwnerAccount[] }>('/apartments/owner-candidates?' + new URLSearchParams({ q: ownerSearch }))).items) }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không tìm được tài khoản.') }
    finally { setSearchBusy(false) }
  }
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
        body: JSON.stringify({ floor: Number(draft.floor), area: draft.area.trim().replace(',', '.'),
          ownerUserId: !apartment ? selectedOwner?.id : undefined, status: draft.status, payerName: draft.payerName.trim() || null, payerPhone: draft.payerPhone.trim() || null, payerAddress: draft.payerAddress.trim() || null }),
      })
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không lưu được căn hộ. Vui lòng thử lại.')
      throw cause
    } finally { pending.current = false; setBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    if (!apartment && !selectedOwner) { setError('Vui lòng tìm và chọn tài khoản chủ hộ.'); return }
    const next: Partial<Record<keyof Draft, string>> = {}
    if (!/^\d+$/.test(draft.floor) || Number(draft.floor) < 1 || Number(draft.floor) > 100) next.floor = 'Tầng là số nguyên từ 1 đến 100.'
    const area = draft.area.trim().replace(',', '.')
    if (!/^\d{1,6}(?:\.\d{1,2})?$/.test(area) || Number(area) <= 0 || Number(area) > 100000) next.area = 'Diện tích từ 0,01 đến 100.000 m², tối đa 2 chữ số thập phân.'
    if (draft.payerName.trim().length > 120) next.payerName = 'Họ tên tối đa 120 ký tự.'
    if (draft.payerPhone.trim() && !/^\+?[0-9]{7,15}$/.test(draft.payerPhone.trim())) next.payerPhone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    if (draft.payerAddress.trim().length > 255) next.payerAddress = 'Địa chỉ tối đa 255 ký tự.'
    setFields(next)
    setError('')
    const first = (Object.keys(next) as (keyof Draft)[])[0]
    if (first) { document.getElementById('apartment-' + first)?.focus(); return }
    if (apartment?.status === 'ACTIVE' && draft.status === 'INACTIVE') setConfirming(true)
    else void save().catch(() => {})
  }
  return <>
    <Modal open title={apartment ? 'Sửa căn hộ' : 'Thêm căn hộ'} onClose={onClose} busy={busy} initialFocus={firstInput}>
      <form id="apartment-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          <p className="ui-hint">{apartment ? `Mã căn hộ: ${apartment.code}` : 'Mã căn hộ được cấp tự động theo dạng CH-000001 sau khi lưu.'}</p>
          <div className="apartment-form-row"><Input id="apartment-floor" ref={firstInput} label="Tầng" type="number" min={1} max={100} step={1}
            value={draft.floor} required disabled={busy} error={fields.floor} onChange={event => change('floor', event.target.value)} />
            <Input id="apartment-area" label="Diện tích (m²)" inputMode="decimal" value={draft.area} required disabled={busy}
              maxLength={9} error={fields.area} placeholder="70,00" onChange={event => change('area', event.target.value)} /></div>
          <div className="ui-field"><label htmlFor="apartment-status">Trạng thái hoạt động</label><select id="apartment-status" className="ui-input"
            disabled={busy} value={draft.status} onChange={event => change('status', event.target.value)}><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Ngừng sử dụng</option></select>
            <p className="ui-hint">Ngừng sử dụng vẫn giữ thông tin căn hộ để tra cứu.</p></div>
          <fieldset className="apartment-payer-fields"><legend>Chủ hộ</legend>
            {apartment ? <p>{apartment.owner ? `${apartment.owner.fullName} (${apartment.owner.username})` : 'Chưa có chủ hộ. Thêm chủ hộ tại trang chi tiết căn hộ.'}</p> : <>
              <p className="ui-hint">Tìm và chọn tài khoản Chủ hộ đã được cấp trước ở Quản lý tài khoản.</p>
              <Input id="apartment-owner-search" label="Tìm tài khoản chủ hộ" value={ownerSearch} maxLength={120} disabled={busy || searchBusy}
                onChange={event => setOwnerSearch(event.target.value)} />
              <Button type="button" variant="secondary" disabled={busy} busy={searchBusy} onClick={() => void findOwners()}>Tìm kiếm</Button>
              <div className="owner-options">{owners.map(owner => <label key={owner.id} className="owner-option">
                <input type="radio" name="apartment-owner" disabled={busy} checked={selectedOwner?.id === owner.id} onChange={() => setSelectedOwner(owner)} />
                <span>{owner.fullName} ({owner.username})</span>
              </label>)}</div>
              {selectedOwner && <p role="status">Chủ hộ: {selectedOwner.fullName} ({selectedOwner.username})</p>}
            </>}
          </fieldset>
        </div>
        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang lưu…">{apartment ? 'Lưu thay đổi' : 'Thêm căn hộ'}</Button></div>
      </form>
    </Modal>
    <ConfirmDialog open={confirming} title="Ngừng sử dụng căn hộ?" description={`Căn hộ ${apartment?.code || ''} sẽ ngừng sử dụng. Thông tin căn hộ vẫn được giữ để tra cứu.`}
      confirmLabel="Ngừng sử dụng" danger onClose={() => setConfirming(false)} onConfirm={save} />
  </>
}
