import { useEffect, useRef, useState } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { PageState } from '../../../components/ui/PageState'

type Member = { id: string; fullName: string; relationship: string; phone: string | null }

export function HouseholdContacts({ onHeadSaved }: { onHeadSaved: (phone: string | null) => void }) {
  const [members, setMembers] = useState<Member[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<Member[]>('/household-contacts', { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setMembers(data) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thông tin liên hệ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])
  return <section className="panel" aria-labelledby="household-contacts-title">
    <h2 id="household-contacts-title">Liên hệ thành viên trong hộ</h2>
    <p className="description">Bạn được sửa trực tiếp số điện thoại của mình và các thành viên. Email được quản lý tại hồ sơ tài khoản; thay đổi thông tin nhân khẩu khác cần Ban quản trị xét duyệt.</p>
    {loading ? <PageState kind="loading" title="Đang tải thành viên…" /> : error ?
      <PageState kind="error" title="Không tải được thành viên" description={error} onRetry={() => setAttempt(value => value + 1)} /> :
      !members.length ? <PageState kind="empty" title="Chưa có thành viên trong hộ" /> : members.map(member => <MemberPhone key={member.id} member={member} onSaved={saved => {
        setMembers(current => current.map(item => item.id === saved.id ? saved : item))
        if (saved.relationship === 'HEAD') onHeadSaved(saved.phone)
      }} />)}
  </section>
}

function MemberPhone({ member, onSaved }: { member: Member; onSaved: (member: Member) => void }) {
  const [phone, setPhone] = useState(member.phone || '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const pending = useRef(false)
  return <form className="profile-fields" aria-busy={busy} onSubmit={async event => {
    event.preventDefault()
    if (pending.current) return
    const value = phone.trim()
    if (value && !/^\+?[0-9]{7,15}$/.test(value)) { setError('Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'); return }
    pending.current = true
    setBusy(true); setError(''); setSuccess('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const saved = await api<Member>(`/household-contacts/members/${member.id}/phone`, {
        method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify({ phone: value || null }),
      })
      setPhone(saved.phone || ''); setSuccess('Đã lưu số điện thoại.'); onSaved(saved)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.fieldErrors.phone || cause.message : cause instanceof Error ? cause.message : 'Không lưu được số điện thoại.')
    } finally { pending.current = false; setBusy(false) }
  }}>
    <Input id={`member-phone-${member.id}`} label={`${member.fullName} — ${member.relationship === 'HEAD' ? 'Chủ hộ' : member.relationship}`}
      type="tel" value={phone} maxLength={20} disabled={busy} error={error}
      onChange={event => { setPhone(event.target.value); setError(''); setSuccess('') }} />
    <div className="profile-actions">
      <Button variant="secondary" disabled={busy || phone === (member.phone || '')} onClick={() => {
        setPhone(member.phone || ''); setError(''); setSuccess('')
        document.getElementById(`member-phone-${member.id}`)?.focus()
      }}>Hủy</Button>
      <Button type="submit" busy={busy} disabled={phone.trim() === (member.phone || '')}>Lưu số điện thoại</Button>
    </div>
    {success && <p role="status">{success}</p>}
  </form>
}
