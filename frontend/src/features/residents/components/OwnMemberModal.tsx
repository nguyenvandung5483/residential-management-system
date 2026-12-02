import { SelectControl } from '../../../components/ui/SelectControl'
import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { formatDate } from '../../../lib/format'
import type { HouseholdDetail } from '../../households/types'
import { GENDER_LABELS, todayIsoVietnam } from '../types'
import type { Resident } from '../types'

const RELATIONSHIPS = ['Vợ', 'Chồng', 'Con', 'Cha', 'Mẹ', 'Anh', 'Chị', 'Em', 'Ông', 'Bà', 'Cháu', 'Khác']
type Props = { household: HouseholdDetail; member: Resident | null; mode: 'add' | 'edit' | 'view'; onClose: () => void; onSaved: (message: string) => void }

export function OwnMemberModal({ household, member, mode, onClose, onSaved }: Props) {
  const [fullName, setFullName] = useState(member?.fullName || '')
  const [birthDate, setBirthDate] = useState(member?.birthDate || '')
  const [gender, setGender] = useState(member?.gender || '')
  const [relationship, setRelationship] = useState(member?.relationship || '')
  const [identityNumber, setIdentityNumber] = useState(member?.identityNumber || '')
  const [phone, setPhone] = useState(member?.phone || '')
  const [startDate, setStartDate] = useState('')
  const [reason, setReason] = useState('')
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const pending = useRef(false)
  const focus = useRef<HTMLInputElement>(null)
  const adding = mode === 'add'
  const view = mode === 'view'

  async function write(path: string, body: unknown, method: 'POST' | 'PUT') {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
    await api(path, { method, headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(body) })
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current || view) return
    const next: Record<string, string> = {}
    const today = todayIsoVietnam()
    if (!fullName.trim()) next.fullName = 'Vui lòng nhập họ và tên.'
    if (!birthDate) next.birthDate = 'Vui lòng nhập ngày sinh.'
    else if (birthDate > today) next.birthDate = 'Ngày sinh không được ở tương lai.'
    if (!gender) next.gender = 'Vui lòng chọn giới tính.'
    if (!relationship) next.relationship = 'Vui lòng chọn quan hệ với chủ hộ.'
    if (!/^[0-9]{12}$/.test(identityNumber.trim())) {
      next.identityNumber = 'Số định danh phải gồm đúng 12 chữ số.'
    }
    if (phone.trim() && !/^\+?[0-9]{7,15}$/.test(phone.trim())) {
      next.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    }
    if (adding && (!startDate || startDate > today || (birthDate && startDate < birthDate) || (household.moveInDate && startDate < household.moveInDate))) {
      next.startDate = 'Ngày bắt đầu phải từ ngày hộ chuyển vào, không trước ngày sinh và không ở tương lai.'
    }
    if (!reason.trim()) next.reason = 'Vui lòng nhập lý do gửi yêu cầu.'
    setFields(next); setError('')
    if (Object.keys(next).length) return

    pending.current = true; setBusy(true)
    try {
      const data = {
        fullName: fullName.trim(),
        birthDate,
        gender,
        relationship,
        identityNumber: identityNumber.trim() || null,
      }
      await write(
        adding ? '/residence-requests/add-member' : '/residence-requests',
        adding
          ? { reason: reason.trim(), data, phone: phone.trim() || null, startDate, note: note.trim() || null }
          : { residentId: Number(member!.id), reason: reason.trim(), data },
        'POST',
      )
      onSaved('Đã gửi yêu cầu. Thông tin chính thức sẽ được cập nhật sau khi Ban quản trị duyệt.')
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không gửi được yêu cầu.')
    } finally {
      pending.current = false; setBusy(false)
    }
  }

  async function savePhone() {
    if (!member || pending.current) return
    if (phone.trim() && !/^\+?[0-9]{7,15}$/.test(phone.trim())) { setError('Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'); return }
    pending.current = true; setBusy(true); setError('')
    try {
      await write(`/household-contacts/members/${member.id}/phone`, { phone: phone.trim() || null }, 'PUT')
      onSaved('Đã cập nhật số điện thoại thành viên.')
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không lưu được số điện thoại.')
    } finally {
      pending.current = false; setBusy(false)
    }
  }

  return <Modal open title={view ? 'Chi tiết thành viên' : adding ? 'Thêm thành viên' : `Chỉnh sửa — ${member?.fullName}`} onClose={onClose} busy={busy} initialFocus={focus}>
    <div className="resident-modal-context"><strong>Căn hộ {household.apartment?.code || 'Chưa ghi nhận'}</strong><span>Chủ hộ: {household.representative?.fullName || 'Chưa ghi nhận'}</span></div>
    {view && member ? <dl className="account-details">{[
      ['Họ và tên', member.fullName],
      ['Ngày sinh', formatDate(member.birthDate)],
      ['Giới tính', member.gender ? GENDER_LABELS[member.gender] : 'Chưa ghi nhận'],
      ['Quan hệ', member.relationship === 'HEAD' ? 'Chủ hộ' : member.relationship],
      ['CCCD', member.identityNumber || 'Chưa ghi nhận'],
      ['Số điện thoại', member.phone || 'Chưa ghi nhận'],
      ['Tình trạng', member.active ? 'Đang cư trú' : 'Đã rời hộ'],
      ['Ghi chú', member.note || 'Không có'],
    ].map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl> : <form onSubmit={submit} noValidate aria-busy={busy}>
      <p className="description">{adding ? 'Khai báo thành viên mới. Chỉ thêm vào danh sách chính thức sau khi Ban quản trị phê duyệt.' : 'Số điện thoại lưu trực tiếp. Các thay đổi hồ sơ khác cần Ban quản trị phê duyệt.'}</p>
      <fieldset className="resident-form-group" disabled={busy}><legend>Thông tin cá nhân</legend><div className="resident-form-grid">
        <Input id="own-fullName" ref={focus} label="Họ và tên *" required maxLength={120} value={fullName} error={fields.fullName || fields['data.fullName']} onChange={e => setFullName(e.target.value)} />
        <Input id="own-birthDate" label="Ngày sinh *" type="date" required max={todayIsoVietnam()} value={birthDate} error={fields.birthDate || fields['data.birthDate']} onChange={e => setBirthDate(e.target.value)} />
        <div className="ui-field"><label htmlFor="own-gender">Giới tính *</label><SelectControl id="own-gender" className="ui-input" required value={gender} onChange={e => setGender(e.target.value)}><option value="">Chọn giới tính</option>{Object.entries(GENDER_LABELS).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</SelectControl>{(fields.gender || fields['data.gender']) && <p className="field-error" role="alert">{fields.gender || fields['data.gender']}</p>}</div>
        <div className="ui-field"><label htmlFor="own-relationship">Quan hệ với chủ hộ *</label><SelectControl id="own-relationship" className="ui-input" value={relationship} disabled={member?.relationship === 'HEAD'} onChange={e => setRelationship(e.target.value)}><option value="">Chọn quan hệ</option>{member?.relationship === 'HEAD' ? <option value="HEAD">Chủ hộ</option> : [...new Set([...RELATIONSHIPS, ...(member?.relationship ? [member.relationship] : [])])].map(value => <option key={value}>{value}</option>)}</SelectControl>{(fields.relationship || fields['data.relationship']) && <p className="field-error" role="alert">{fields.relationship || fields['data.relationship']}</p>}</div>
        <Input id="own-identityNumber" label="CCCD / Định danh (12 số) *" maxLength={12} value={identityNumber} error={fields.identityNumber || fields['data.identityNumber']} onChange={e => setIdentityNumber(e.target.value)} />
        <div><Input id="own-phone" label="Số điện thoại (không bắt buộc)" type="tel" maxLength={20} value={phone} error={fields.phone} onChange={e => setPhone(e.target.value)} />{!adding && <Button variant="secondary" disabled={busy || phone.trim() === (member?.phone || '')} onClick={() => void savePhone()}>Lưu số điện thoại</Button>}</div>
      </div></fieldset>
      <fieldset className="resident-form-group" disabled={busy}><legend>{adding ? 'Thông tin cư trú' : 'Đề nghị cập nhật'}</legend><div className="resident-form-grid">
        {adding && <Input id="own-startDate" label="Ngày bắt đầu sinh sống *" type="date" required value={startDate} error={fields.startDate} onChange={e => setStartDate(e.target.value)} />}
        <Input id="own-reason" label={adding ? 'Lý do bổ sung thành viên *' : 'Lý do cập nhật *'} required maxLength={500} value={reason} error={fields.reason} onChange={e => setReason(e.target.value)} />
        {adding && <div className="ui-field resident-form-wide"><label htmlFor="own-note">Ghi chú (không bắt buộc)</label><textarea id="own-note" className="ui-input" rows={3} maxLength={255} value={note} onChange={e => setNote(e.target.value)} /></div>}
      </div></fieldset>
      {error && <p className="login-error" role="alert">{error}</p>}
      {!adding && phone.trim() !== (member?.phone || '') && <p className="ui-hint">Số điện thoại chưa lưu. Dùng nút Lưu số điện thoại trước khi gửi yêu cầu sửa hồ sơ.</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy bỏ</Button><Button type="submit" busy={busy} disabled={!adding && phone.trim() !== (member?.phone || '')}>Gửi yêu cầu</Button></div>
    </form>}
  </Modal>
}
