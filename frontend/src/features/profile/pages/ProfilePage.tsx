import { AppIcon } from '../../../components/ui/AppIcon'
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Input } from '../../../components/ui/Input'
import { PageState } from '../../../components/ui/PageState'
import { Button } from '../../../components/ui/Button'
import { Modal } from '../../../components/ui/Modal'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ChangePasswordForm } from '../components/ChangePasswordForm'
import { Link } from 'react-router'

type Profile = { id: string; username: string; fullName: string; email: string | null; phone: string | null; role: 'ADMIN' | 'STAFF' | 'RESIDENT'; createdAt: string; updatedAt: string }
type Draft = { fullName: string; email: string; phone: string }
const draftOf = (profile: Profile): Draft => ({ fullName: profile.fullName, email: profile.email || '', phone: profile.phone || '' })

export function ProfilePage() {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const { updateOwnName } = useAuth()
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState<Draft>({ fullName: '', email: '', phone: '' })
  const [fields, setFields] = useState<Partial<Record<keyof Draft, string>>>({})
  const [saving, setSaving] = useState(false)
  const [changingPassword, setChangingPassword] = useState(false)
  const [passwordOpen, setPasswordOpen] = useState(false)
  const [saveError, setSaveError] = useState('')
  const [success, setSuccess] = useState('')
  const pending = useRef(false)
  const editButton = useRef<HTMLButtonElement>(null)
  const fullNameInput = useRef<HTMLInputElement>(null)
  useEffect(() => { if (editing) (profile?.role === 'RESIDENT' ? document.getElementById('profile-email') : fullNameInput.current)?.focus() }, [editing, profile?.role])
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<Profile>('/users/me', { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) { setProfile(data); setDraft(draftOf(data)) } })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])
  function change(field: keyof Draft, value: string) {
    setDraft(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [field]: undefined }))
    setSaveError('')
  }
  function cancel() {
    if (pending.current || !profile) return
    setDraft(draftOf(profile))
    setFields({})
    setSaveError('')
    setEditing(false)
    requestAnimationFrame(() => editButton.current?.focus())
  }
  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!editing || pending.current) return
    const normalized = { fullName: draft.fullName.trim(), email: draft.email.trim(), phone: draft.phone.trim() }
    const next: Partial<Record<keyof Draft, string>> = {}
    if (!normalized.fullName) next.fullName = 'Vui lòng nhập họ và tên.'
    else if (normalized.fullName.length > 120) next.fullName = 'Họ và tên tối đa 120 ký tự.'
    if (normalized.email && (normalized.email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalized.email))) next.email = 'Email chưa hợp lệ.'
    if (normalized.phone && !/^\+?[0-9]{7,15}$/.test(normalized.phone)) next.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    setFields(next)
    setSaveError('')
    setSuccess('')
    const first = (Object.keys(next) as (keyof Draft)[])[0]
    if (first) { document.getElementById(({ fullName: 'profile-full-name', email: 'profile-email', phone: 'profile-phone' })[first])?.focus(); return }
    pending.current = true
    setSaving(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<Profile>('/users/me', { method: 'PUT', headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({ fullName: normalized.fullName, email: normalized.email || null, phone: normalized.phone || null }) })
      setProfile(updated)
      setDraft(draftOf(updated))
      updateOwnName(updated.id, updated.fullName)
      setEditing(false)
      setSuccess('Đã lưu hồ sơ.')
      requestAnimationFrame(() => editButton.current?.focus())
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setSaveError(cause instanceof Error ? cause.message : 'Không lưu được hồ sơ. Vui lòng thử lại.')
    } finally { pending.current = false; setSaving(false) }
  }
  return <>
    <section className="dashboard-intro"><p className="eyebrow">TÀI KHOẢN CỦA BẠN</p><h1>Hồ sơ cá nhân</h1>
      <p className="description">Quản lý thông tin cá nhân và liên hệ của tài khoản đang đăng nhập.</p></section>
    {loading ? <PageState kind="loading" title="Đang tải hồ sơ…" /> : error ? <PageState kind="error" title="Không tải được hồ sơ" description={error} onRetry={() => setAttempt(value => value + 1)} /> : profile &&
      <div className="dashboard-grid">
        <section className="panel" aria-labelledby="profile-details-title">
          <div className="panel-heading"><h2 id="profile-details-title">Thông tin cá nhân</h2><Badge>{profile.role}</Badge></div>
          <dl className="account-details">
            <div><dt>Tên đăng nhập</dt><dd>{profile.username}</dd></div>
            <div><dt>Họ và tên</dt><dd>{profile.fullName}</dd></div>
            <div><dt>Email</dt><dd>{profile.email || 'Chưa cập nhật'}</dd></div>
            <div><dt>Số điện thoại</dt><dd>{profile.phone || 'Chưa cập nhật'}</dd></div>
            <div><dt>Vai trò</dt><dd>{profile.role === 'ADMIN' ? 'Quản trị viên' : profile.role === 'RESIDENT' ? 'Cư dân' : 'Nhân viên'}</dd></div>
          </dl>
          {success && <p className="profile-success" role="status">{success}</p>}
          <div className="profile-actions">
            {profile.role === 'ADMIN' && <Link className="ui-button ui-button--secondary" to="/settings/integrations"><AppIcon name="settings" />Cấu hình thanh toán & Gmail</Link>}
            <Button variant="secondary" onClick={() => setPasswordOpen(true)}><AppIcon name="key" />Đổi mật khẩu</Button>
            <Button ref={editButton} onClick={() => { setDraft(draftOf(profile)); setFields({}); setSaveError(''); setSuccess(''); setEditing(true) }}><AppIcon name="pencil" />Cập nhật thông tin</Button>
          </div>
          {editing && <Modal open title="Cập nhật thông tin" onClose={cancel} busy={saving}>
          <form onSubmit={save} noValidate aria-busy={saving}>
          <div className="profile-fields">
            <Input id="profile-username" label="Tên đăng nhập" value={profile.username} readOnly hint="Tên đăng nhập không thể thay đổi." />
            <Input id="profile-full-name" ref={fullNameInput} label="Họ và tên" autoComplete="name" value={draft.fullName} readOnly={!editing || profile.role === 'RESIDENT'} disabled={saving}
              hint={profile.role === 'RESIDENT' ? 'Thay đổi họ tên cần được Ban quản trị xét duyệt.' : undefined} required maxLength={120} error={fields.fullName} onChange={event => change('fullName', event.target.value)} />
            <Input id="profile-email" label="Email" type="email" autoComplete="email" value={draft.email} placeholder="Chưa cập nhật" readOnly={!editing} disabled={saving}
              maxLength={254} error={fields.email} onChange={event => change('email', event.target.value)} />
            <Input id="profile-phone" label="Số điện thoại" type="tel" autoComplete="tel" value={draft.phone} placeholder="Chưa cập nhật" readOnly={!editing} disabled={saving}
              maxLength={20} error={fields.phone} hint={editing ? '7–15 chữ số, có thể bắt đầu bằng +. Có thể để trống.' : undefined} onChange={event => change('phone', event.target.value)} />
              <Input id="profile-role" label="Vai trò" value={profile.role === 'ADMIN' ? 'Quản trị viên' : profile.role === 'RESIDENT' ? 'Cư dân' : 'Nhân viên'} readOnly hint="Vai trò do quản trị viên cấp và quản lý." />
          </div>
          {saveError && <p className="login-error" role="alert">{saveError}</p>}
          <div className="profile-actions">
            <Button variant="secondary" disabled={saving} onClick={cancel}>Hủy</Button>
            <Button type="submit" busy={saving} busyLabel="Đang lưu…"><AppIcon name="save" />Lưu thay đổi</Button>
          </div>
          </form>
          </Modal>}
        </section>
        <div className="profile-side-column"><section className="panel" aria-labelledby="profile-account-title"><h2 id="profile-account-title">Thông tin tài khoản</h2>
          <dl className="account-details"><div><dt>Ngày tạo</dt><dd>{formatDateTime(profile.createdAt)}</dd></div>
            <div><dt>Cập nhật gần nhất</dt><dd>{formatDateTime(profile.updatedAt)}</dd></div></dl>
          <p className="footnote">Thời gian hiển thị theo giờ Việt Nam. Khi chưa có thông tin liên hệ, trường tương ứng sẽ hiện “Chưa cập nhật”.</p>
        </section>
        </div>
        {passwordOpen && <Modal open title="Đổi mật khẩu" busy={changingPassword} onClose={() => { if (!changingPassword) setPasswordOpen(false) }}>
          <ChangePasswordForm onBusyChange={setChangingPassword} onCancel={() => setPasswordOpen(false)} />
        </Modal>}
      </div>}
    {profile?.role === 'RESIDENT' && !loading && !error && <p className="ui-hint">Quản lý và bổ sung thành viên tại <Link className="apartment-link" to="/my-household">Hộ gia đình</Link>; theo dõi xét duyệt tại <Link className="apartment-link" to="/my-requests">Yêu cầu của tôi</Link>.</p>}
  </>
}
