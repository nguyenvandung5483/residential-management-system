import { useEffect, useState } from 'react'
import { api } from '../../../lib/api'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { PageState } from '../../../components/ui/PageState'

type Details = { fullName: string; dateOfBirth: string | null; gender: string | null; relationship: string; nationalId: string | null; status: string }
type Request = { id: string; residentName: string; data: string | Details; reason: string; status: string; reviewNote: string | null }
type Member = { id: string; fullName: string }
const labels: Record<string, string> = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối', CANCELLED: 'Đã hủy' }
const fields: { key: keyof Details; label: string; type?: string; max?: number }[] = [
  { key: 'fullName', label: 'Họ và tên đề nghị', max: 120 }, { key: 'dateOfBirth', label: 'Ngày sinh', type: 'date' },
  { key: 'nationalId', label: 'CCCD / Định danh', max: 20 }, { key: 'relationship', label: 'Quan hệ với chủ hộ', max: 60 },
]

export function ResidenceRequestsPage() {
  const { user } = useAuth()
  const resident = user?.role === 'RESIDENT'
  const [items, setItems] = useState<Request[]>([])
  const [members, setMembers] = useState<Member[]>([])
  const [selected, setSelected] = useState('')
  const [details, setDetails] = useState<Details | null>(null)
  const [reason, setReason] = useState('')
  const [notes, setNotes] = useState<Record<string, string>>({})
  const [page, setPage] = useState(0)
  const [attempt, setAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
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
    if (!selected) return
    const controller = new AbortController()
    api<Details>(`/residence-requests/members/${selected}`, { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setDetails(data) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ.') })
    return () => controller.abort()
  }, [selected])
  async function write(path: string, body: unknown, method: 'POST' | 'PUT' = 'PUT') {
    if (busy) return
    setBusy(true); setError(''); setNotice('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(path, { method, headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(body) })
      setNotice('Đã lưu yêu cầu.'); setAttempt(value => value + 1)
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không lưu được yêu cầu.') }
    finally { setBusy(false) }
  }
  function change(field: keyof Details, value: string) { setDetails(current => current ? { ...current, [field]: value || null } : null) }
  return <>
    <section className="dashboard-intro"><h1>Yêu cầu cập nhật nhân khẩu</h1><p className="description">{resident ? 'Thông tin chính thức chỉ thay đổi sau khi Ban quản trị duyệt. Email và số điện thoại được sửa trực tiếp tại Hồ sơ cá nhân.' : 'Kiểm tra thông tin trước khi duyệt. Từ chối cần ghi rõ lý do.'}</p></section>
    {notice && <p role="status">{notice}</p>}{error && <p className="login-error" role="alert">{error}</p>}
    {resident && <section className="panel"><h2>Gửi đề nghị thay đổi</h2>
      <div className="ui-field"><label htmlFor="request-member">Thành viên</label><select id="request-member" className="ui-input" disabled={busy} value={selected} onChange={event => setSelected(event.target.value)}>
        <option value="">Chọn thành viên</option>{members.map(member => <option key={member.id} value={member.id}>{member.fullName}</option>)}
      </select></div>
      {details && <form className="profile-fields" onSubmit={event => { event.preventDefault(); void write('/residence-requests', { residentId: Number(selected), reason: reason.trim(), data: details }, 'POST') }}>
        {fields.map(field => <Input key={field.key} id={`request-${field.key}`} label={field.label} type={field.type || 'text'} value={details[field.key] || ''} maxLength={field.max}
          required={field.key === 'fullName' || field.key === 'relationship'} readOnly={field.key === 'relationship' && details.relationship === 'HEAD'} disabled={busy} onChange={event => change(field.key, event.target.value)} />)}
        <div className="ui-field"><label htmlFor="request-gender">Giới tính</label><select id="request-gender" className="ui-input" value={details.gender || ''} disabled={busy} onChange={event => change('gender', event.target.value)}><option value="">Chưa xác định</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="OTHER">Khác</option></select></div>
        <div className="ui-field"><label htmlFor="request-status">Thông tin cư trú đề nghị</label><select id="request-status" className="ui-input" value={details.status} disabled={busy} onChange={event => change('status', event.target.value)}><option value="RESIDING">Đang cư trú</option><option value="TEMPORARY_RESIDENT">Tạm trú</option><option value="TEMPORARY_ABSENT">Tạm vắng</option></select></div>
        <Input id="request-reason" label="Lý do thay đổi" value={reason} required maxLength={500} disabled={busy} onChange={event => setReason(event.target.value)} /><Button type="submit" busy={busy}>Gửi Ban quản trị xét duyệt</Button>
      </form>}
    </section>}
    <section className="panel"><h2>{resident ? 'Yêu cầu của bạn' : 'Danh sách yêu cầu'}</h2>
      {loading ? <PageState kind="loading" title="Đang tải yêu cầu…" /> : !items.length ? <p>Không có yêu cầu.</p> : items.map(item => {
        const data: Details = typeof item.data === 'string' ? JSON.parse(item.data) as Details : item.data
        return <article key={item.id} className="panel"><h3>{item.residentName} — {labels[item.status] || item.status}</h3><p>Lý do: {item.reason}</p>
          <dl className="account-details">{fields.map(field => <div key={field.key}><dt>{field.label}</dt><dd>{data[field.key] || 'Chưa có'}</dd></div>)}
            <div><dt>Giới tính</dt><dd>{data.gender === 'MALE' ? 'Nam' : data.gender === 'FEMALE' ? 'Nữ' : data.gender === 'OTHER' ? 'Khác' : 'Chưa có'}</dd></div>
            <div><dt>Cư trú</dt><dd>{data.status === 'RESIDING' ? 'Đang cư trú' : data.status === 'TEMPORARY_ABSENT' ? 'Tạm vắng' : 'Tạm trú'}</dd></div></dl>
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
