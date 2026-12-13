import { SelectControl } from '../../components/ui/SelectControl'
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../lib/api'
import { Button } from '../../components/ui/Button'
import { AppIcon } from '../../components/ui/AppIcon'
import { Modal } from '../../components/ui/Modal'
import type { HouseholdPage } from '../households/types'
import { householdTitle } from '../households/types'
import { vehicleMutation } from './api'
import { today, typeLabels } from './types'
import type { Vehicle, VehicleType } from './types'

type Props = { vehicle?: Vehicle; householdId?: string; registerAgain?: boolean; onClose: () => void; onSaved: () => void }
export function VehicleEditor({ vehicle, householdId, registerAgain, onClose, onSaved }: Props) {
  const [plate, setPlate] = useState(vehicle?.licensePlate || '')
  const [type, setType] = useState<VehicleType>(vehicle?.vehicleType || 'MOTORBIKE')
  const [household, setHousehold] = useState(householdId || vehicle?.householdId || '')
  const [start, setStart] = useState(registerAgain ? today() : vehicle?.startDate || today())
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [options, setOptions] = useState<HouseholdPage | null>(null)
  const [loadError, setLoadError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const [error, setError] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [householdLabel, setHouseholdLabel] = useState('')
  const [householdOpen, setHouseholdOpen] = useState(false)
  const householdSearch = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (!householdId || vehicle) return
    const controller = new AbortController()
    setHouseholdLabel('')
    api<HouseholdPage['items'][number]>(`/households/${householdId}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setHouseholdLabel(`Căn ${result.apartment.code} · ${householdTitle(result)}`) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hộ gia đình.') })
    return () => controller.abort()
  }, [householdId, vehicle])
  useEffect(() => {
    if (householdId || vehicle) return
    const controller = new AbortController()
    setLoadError(''); setOptions(null)
    const timer = setTimeout(() => {
      api<HouseholdPage>('/households?' + new URLSearchParams({ q: query, status: 'ACTIVE', page: String(page), size: '20' }), { signal: controller.signal })
        .then(result => { if (!controller.signal.aborted) setOptions(result) })
        .catch((e: unknown) => { if (!controller.signal.aborted) setLoadError(e instanceof Error ? e.message : 'Không tải được hộ gia đình') })
    }, 250)
    return () => { clearTimeout(timer); controller.abort() }
  }, [query, page, householdId, attempt, vehicle])
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!household) { setFields({ householdId: 'Vui lòng chọn hộ gia đình trong kết quả tìm kiếm.' }); householdSearch.current?.focus(); return }
    if (pending.current) return
    pending.current = true; setBusy(true); setError(''); setFields({})
    try {
      await vehicleMutation<Vehicle>(vehicle ? `/vehicles/${vehicle.id}${registerAgain ? '/registrations' : ''}` : '/vehicles',
        { householdId: household, licensePlate: plate, vehicleType: type, startDate: start }, vehicle && !registerAgain ? 'PUT' : 'POST')
      onSaved()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Không lưu được phương tiện')
      if (e instanceof ApiError) setFields(e.fieldErrors)
    } finally { pending.current = false; setBusy(false) }
  }
  return <Modal open title={registerAgain ? 'Đăng ký gửi xe lại' : vehicle ? 'Chỉnh sửa phương tiện' : 'Đăng ký phương tiện'} onClose={onClose} busy={busy}>
    <form onSubmit={submit}>
      <fieldset disabled={busy} className="vehicle-form">
        {householdId && !vehicle && <div className="ui-field"><label htmlFor="vehicle-fixed-household">Hộ gia đình</label><input className="ui-input" id="vehicle-fixed-household" readOnly value={householdLabel || `Hộ #${householdId}`} /></div>}
        {vehicle && <div className="ui-field"><label htmlFor="vehicle-owner">Hộ gia đình</label><input className="ui-input" id="vehicle-owner" readOnly value={'Căn ' + vehicle.apartmentCode + ' · ' + (vehicle.headName || 'Hộ #' + vehicle.householdId)} /></div>}
        {!householdId && !vehicle && <div className="ui-field vehicle-household-picker" onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) setHouseholdOpen(false) }}>
          <label htmlFor="vehicle-household-search">Hộ gia đình</label>
          <input ref={householdSearch} className="ui-input" id="vehicle-household-search" role="combobox" aria-expanded={householdOpen} aria-controls="vehicle-household-results" aria-autocomplete="list" aria-describedby="vehicle-household-hint" aria-invalid={!!fields.householdId} autoComplete="off"
            placeholder="Tìm theo căn hộ hoặc tên chủ hộ…" value={householdOpen ? query : householdLabel} maxLength={120}
            onFocus={() => setHouseholdOpen(true)} onChange={e => { setQuery(e.target.value); setPage(0); setHouseholdOpen(true) }}
            onKeyDown={event => {
              if (event.key === 'Escape') { event.preventDefault(); event.stopPropagation(); setHouseholdOpen(false) }
              if (event.key === 'ArrowDown') { event.preventDefault(); event.currentTarget.parentElement?.querySelector<HTMLButtonElement>('[role="option"]')?.focus() }
              if (event.key === 'Enter' && householdOpen) event.preventDefault()
            }} />
          <small id="vehicle-household-hint">Chọn hộ đang cư trú từ kết quả tìm kiếm.</small>
          {householdOpen && <div className="vehicle-household-results">
            {loadError ? <p role="alert">{loadError} <Button variant="secondary" onClick={() => setAttempt(v => v + 1)}>Thử lại</Button></p> : !options ? <p role="status">Đang tìm hộ gia đình…</p> : <>
              <div id="vehicle-household-results" role="listbox" aria-label="Hộ gia đình đang cư trú">
                {options.items.filter(h => h.active).map(h => <button type="button" role="option" aria-selected={household === h.id} key={h.id} className="ui-dropdown-option"
                  onClick={() => { setHousehold(h.id); setHouseholdLabel(`${h.apartment.code} · ${householdTitle(h)}`); setQuery(''); setPage(0); setFields(current => ({ ...current, householdId: '' })); householdSearch.current?.focus(); setHouseholdOpen(false) }}
                  onKeyDown={event => {
                    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') { event.preventDefault(); const next = event.key === 'ArrowDown' ? event.currentTarget.nextElementSibling : event.currentTarget.previousElementSibling; if (next instanceof HTMLButtonElement) next.focus(); else householdSearch.current?.focus() }
                    if (event.key === 'Escape') { event.preventDefault(); event.stopPropagation(); householdSearch.current?.focus(); setHouseholdOpen(false) }
                  }}><span>{h.apartment.code} · {householdTitle(h)}</span>{household === h.id && <AppIcon name="check" />}</button>)}
              </div>
              {!options.items.length && <p role="status">Không tìm thấy hộ đang cư trú.</p>}
              {options.totalPages > 1 && <div className="vehicle-actions"><Button variant="secondary" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Trước</Button><span>Trang {page + 1} / {options.totalPages}</span><Button variant="secondary" disabled={page + 1 >= options.totalPages} onClick={() => setPage(p => p + 1)}>Sau</Button></div>}
            </>}
          </div>}
        </div>}
        {fields.householdId && <p role="alert">{fields.householdId}</p>}
        <div className="ui-field"><label htmlFor="vehicle-plate">Biển số</label><input className="ui-input" id="vehicle-plate" required maxLength={40} value={plate} onChange={e => setPlate(e.target.value)} autoFocus />
          <small>Ví dụ: 29A-123.45. Hệ thống tự chuẩn hóa khi lưu.</small>{fields.licensePlate && <p role="alert">{fields.licensePlate}</p>}</div>
        <div className="ui-field"><label htmlFor="vehicle-type">Loại phương tiện</label><SelectControl className="ui-input" id="vehicle-type" value={type} onChange={e => setType(e.target.value as VehicleType)}>{Object.entries(typeLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</SelectControl></div>
        <div className="ui-field"><label htmlFor="vehicle-start">Ngày bắt đầu gửi xe</label><input className="ui-input" id="vehicle-start" required type="date" max="9999-12-31" value={start} onChange={e => setStart(e.target.value)} />{fields.startDate && <p role="alert">{fields.startDate}</p>}</div>
      </fieldset>
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button><Button type="submit" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu đăng ký'}</Button></div>
    </form>
  </Modal>
}
