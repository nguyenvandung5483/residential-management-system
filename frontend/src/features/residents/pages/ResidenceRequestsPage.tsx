import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { PageState } from '../../../components/ui/PageState'
import { todayIsoVietnam } from '../types'

type Details = {
  fullName: string
  birthDate: string | null
  gender: string | null
  relationship: string
  identityNumber: string | null
  dateOfBirth?: string | null
  nationalId?: string | null
}
type Addition = { data: Details; phone: string | null; reason: string; startDate?: string; note?: string | null }
type Request = { id: string; residentName: string; requestType?: string; data: string | Details | Addition; reason: string; status: string; reviewNote: string | null }
type Member = { id: string; fullName: string }
const labels: Record<string, string> = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối', CANCELLED: 'Đã hủy' }
const fields: { key: 'fullName' | 'birthDate' | 'identityNumber' | 'relationship'; label: string; type?: string; max?: number }[] = [
  { key: 'fullName', label: 'Họ và tên đề nghị', max: 120 },
  { key: 'birthDate', label: 'Ngày sinh', type: 'date' },
  { key: 'identityNumber', label: 'CCCD / Định danh', max: 20 },
  { key: 'relationship', label: 'Quan hệ với chủ hộ', max: 60 },
]

export function ResidenceRequestsPage() {
  const { user } = useAuth()
  const resident = user?.role === 'RESIDENT'
  const [items, setItems] = useState<Request[]>([])
  const [members, setMembers] = useState<Member[]>([])
  const [params, setParams] = useSearchParams()
  const selected = params.get('memberId') || ''
  const adding = resident && params.get('action') === 'add-member'
  const [phone, setPhone] = useState('')
  const [startDate, setStartDate] = useState(todayIsoVietnam())
  const [details, setDetails] = useState<Details | null>(null)
  const [reason, setReason] = useState('')
  const [notes, setNotes] = useState<Record<string, string>>({})
  const [page, setPage] = useState(0)
  const [attempt, setAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const sending = useRef(false)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    api<Request[]>(`/residence-requests?page=${page}`, { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setItems(data) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được yêu cầu.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    if (resident) api<Member[]>('/household-contacts', { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setMembers(data) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thành viên.') })
    return () => controller.abort()
  }, [resident, page, attempt])

  useEffect(() => {
    setDetails(null)
    setReason('')
    setPhone('')
    setStartDate(todayIsoVietnam())
    if (adding) { setDetails({ fullName: '', birthDate: null, gender: null, relationship: '', identityNumber: null }); return }
    if (!selected || !resident) return
    const controller = new AbortController()
    api<Details>(`/residence-requests/members/${selected}`, { signal: controller.signal })
      .then(data => {
        if (!controller.signal.aborted) {
          setDetails({
            fullName: data.fullName,
            birthDate: data.birthDate ?? data.dateOfBirth ?? null,
            gender: data.gender ?? null,
            relationship: data.relationship,
            identityNumber: data.identityNumber ?? data.nationalId ?? null,
          })
        }
      })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ.') })
    return () => controller.abort()
  }, [selected, resident, adding])

  async function write(path: string, body: unknown, method: 'POST' | 'PUT' = 'PUT') {
    if (sending.current) return
    sending.current = true
    setBusy(true); setError(''); setNotice('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(path, { method, headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(body) })
      setNotice('Đã lưu yêu cầu.'); setAttempt(value => value + 1)
      if (path === '/residence-requests/add-member') { setParams({}); setDetails(null) }
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không lưu được yêu cầu.') }
    finally { sending.current = false; setBusy(false) }
  }

  function change(field: keyof Details, value: string) {
    setDetails(current => current ? { ...current, [field]: value || null } : null)
  }

  function submitPayload() {
    if (!details) return null
    return {
      fullName: details.fullName.trim(),
      birthDate: details.birthDate,
      gender: details.gender,
      relationship: details.relationship,
      identityNumber: details.identityNumber?.trim() || null,
    }
  }

  return <>
    <section className="dashboard-intro"><h1>Yêu cầu cập nhật nhân khẩu</h1><p className="description">{resident ? 'Thông tin chính thức chỉ thay đổi sau khi Ban quản trị duyệt. Email và số điện thoại được sửa trực tiếp tại Hồ sơ cá nhân.' : 'Kiểm tra thông tin trước khi duyệt. Từ chối cần ghi rõ lý do.'}</p></section>
    {notice && <p role="status">{notice}</p>}{error && <p className="login-error" role="alert">{error}</p>}
    {resident && <section className="panel"><div className="panel-heading"><h2>{adding ? 'Đề nghị thêm thành viên vào hộ' : 'Cập nhật thông tin thành viên'}</h2><Link className="apartment-link" to="/profile">← Hồ sơ cá nhân</Link></div>
      {!adding && <><div className="profile-actions"><Button disabled={busy} onClick={() => { setError(''); setNotice(''); setParams({ action: 'add-member' }) }}>Thêm thành viên</Button></div>
      <div className="ui-field"><label htmlFor="request-member">Thành viên</label><SelectControl id="request-member" className="ui-input" disabled={busy} value={selected} onChange={event => { setError(''); setParams(event.target.value ? { memberId: event.target.value } : {}) }}>
        <option value="">Chọn thành viên</option>{members.map(member => <option key={member.id} value={member.id}>{member.fullName}</option>)}
      </SelectControl></div></>}
      {adding && <p className="description">Thành viên chỉ được thêm chính thức sau khi Ban quản trị duyệt. Không tạo tài khoản đăng nhập cho thành viên mới.</p>}
      {details && <form className="profile-fields" onSubmit={event => {
        event.preventDefault()
        const normalized = submitPayload()
        if (!normalized) return
        void write(
          adding ? '/residence-requests/add-member' : '/residence-requests',
          adding
            ? { reason: reason.trim(), data: normalized, phone: phone.trim() || null, startDate }
            : { residentId: Number(selected), reason: reason.trim(), data: normalized },
          'POST',
        )
      }}>
        {fields.map(field => <Input key={field.key} id={`request-${field.key}`} label={field.label} type={field.type || 'text'} value={details[field.key] || ''} maxLength={field.max}
          required={field.key === 'fullName' || field.key === 'relationship' || field.key === 'birthDate'}
          readOnly={field.key === 'relationship' && details.relationship === 'HEAD'} disabled={busy} onChange={event => change(field.key, event.target.value)} />)}
        <div className="ui-field"><label htmlFor="request-gender">Giới tính *</label><SelectControl id="request-gender" className="ui-input" required value={details.gender || ''} disabled={busy} onChange={event => change('gender', event.target.value)}><option value="">Chọn giới tính</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="OTHER">Khác</option></SelectControl></div>
        {adding && <Input id="request-startDate" label="Ngày bắt đầu sinh sống *" type="date" required max={todayIsoVietnam()} value={startDate} disabled={busy} onChange={event => setStartDate(event.target.value)} />}
        {adding && <Input id="request-phone" label="Số điện thoại thành viên" type="tel" maxLength={20} value={phone} disabled={busy} onChange={event => setPhone(event.target.value)} />}
        <Input id="request-reason" label={adding ? 'Lý do thêm thành viên' : 'Lý do thay đổi'} value={reason} required maxLength={500} disabled={busy} onChange={event => setReason(event.target.value)} />
        <div className="profile-actions">{adding && <Button variant="secondary" disabled={busy} onClick={() => setParams({})}>Hủy</Button>}<Button type="submit" busy={busy}>Gửi Ban quản trị xét duyệt</Button></div>
      </form>}
    </section>}
    <section className="panel"><h2>{resident ? 'Yêu cầu của bạn' : 'Danh sách yêu cầu'}</h2>
      {loading ? <PageState kind="loading" title="Đang tải yêu cầu…" /> : !items.length ? <p>Không có yêu cầu.</p> : items.map(item => {
        const payload = typeof item.data === 'string' ? JSON.parse(item.data) as Details | Addition : item.data
        const raw = 'data' in payload ? payload.data : payload
        const data: Details = {
          fullName: raw.fullName,
          birthDate: raw.birthDate ?? raw.dateOfBirth ?? null,
          gender: raw.gender ?? null,
          relationship: raw.relationship,
          identityNumber: raw.identityNumber ?? raw.nationalId ?? null,
        }
        return <article key={item.id} className="panel"><h3>{item.requestType === 'ADD_RESIDENT' ? 'Thêm thành viên: ' : ''}{item.residentName} — {labels[item.status] || item.status}</h3><p>Lý do: {item.reason}</p>
          <dl className="account-details">{fields.map(field => <div key={field.key}><dt>{field.label}</dt><dd>{field.key === 'birthDate' ? formatDate(data.birthDate) : field.key === 'relationship' && data.relationship === 'HEAD' ? 'Chủ hộ' : data[field.key] || 'Chưa có'}</dd></div>)}
            <div><dt>Giới tính</dt><dd>{data.gender === 'MALE' ? 'Nam' : data.gender === 'FEMALE' ? 'Nữ' : data.gender === 'OTHER' ? 'Khác' : 'Chưa có'}</dd></div>
            {'data' in payload && <><div><dt>Số điện thoại</dt><dd>{payload.phone || 'Chưa có'}</dd></div><div><dt>Ngày bắt đầu sinh sống</dt><dd>{formatDate(payload.startDate)}</dd></div><div><dt>Ghi chú</dt><dd>{payload.note || 'Không có'}</dd></div></>}</dl>
          {item.reviewNote && <p>Ý kiến Ban quản trị: {item.reviewNote}</p>}
          {item.status === 'PENDING' && (resident ? <Button disabled={busy} onClick={() => void write(`/residence-requests/${item.id}/cancel`, {})}>Hủy yêu cầu</Button> : <>
            <Input id={`review-note-${item.id}`} label="Ý kiến / lý do từ chối" maxLength={500} value={notes[item.id] || ''} disabled={busy} onChange={event => setNotes(current => ({ ...current, [item.id]: event.target.value }))} />
            <div className="profile-actions"><Button disabled={busy} onClick={() => void write(`/residence-requests/${item.id}/review`, { approved: true, note: notes[item.id] || null })}>Duyệt</Button><Button variant="secondary" disabled={busy || !notes[item.id]?.trim()} onClick={() => void write(`/residence-requests/${item.id}/review`, { approved: false, note: notes[item.id] })}>Từ chối</Button></div>
          </>)}
        </article>
      })}
      <div className="profile-actions"><Button disabled={page === 0 || busy || loading} onClick={() => setPage(value => value - 1)}>Trang trước</Button><span>Trang {page + 1}</span><Button disabled={items.length < 20 || busy || loading} onClick={() => setPage(value => value + 1)}>Trang sau</Button></div>
    </section>
  </>
}
