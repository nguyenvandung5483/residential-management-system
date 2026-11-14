import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router'
import { api } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Pagination } from '../../../components/ui/Pagination'
import type { Apartment, OwnerAccount } from '../types'

type Result = { items: OwnerAccount[]; totalElements: number }
export function AssignOwnerDialog({ apartment, onClose, onSaved }: { apartment: Apartment; onClose: () => void; onSaved: (apartment: Apartment) => void }) {
  const [query, setQuery] = useState('')
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState<Result | null>(null)
  const [selected, setSelected] = useState<OwnerAccount | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const first = useRef<HTMLInputElement>(null)
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setLoadError(''); setSelected(null)
    api<Result>('/apartments/owner-candidates?' + new URLSearchParams({ q: query, page: String(page) }), { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setResult(data) })
      .catch(cause => { if (!controller.signal.aborted) setLoadError(cause instanceof Error ? cause.message : 'Không tìm được tài khoản.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [query, page, attempt])
  function find(event: FormEvent) { event.preventDefault(); setQuery(search.trim()); setPage(0); setAttempt(value => value + 1); setError('') }
  async function assign() {
    if (!selected || pending.current) return
    pending.current = true; setBusy(true); setError('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<Apartment>(`/apartments/${apartment.id}/owner`, { method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify({ userId: selected.id }) })
      onSaved(updated)
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thêm được chủ hộ.') }
    finally { pending.current = false; setBusy(false) }
  }
  return <Modal open title={`Thêm chủ hộ — ${apartment.code}`} onClose={onClose} busy={busy} initialFocus={first}>
    <p className="description">Chọn tài khoản Chủ hộ đang hoạt động đã được cấp trước đó.</p>
    <form onSubmit={find} className="owner-search-form">
      <Input id="owner-search" ref={first} label="Tìm tài khoản chủ hộ" value={search} maxLength={120} disabled={busy}
        placeholder="Họ tên hoặc tên đăng nhập" onChange={event => setSearch(event.target.value)} />
      <Button type="submit" variant="secondary" disabled={busy}>Tìm kiếm</Button>
    </form>
    {loading ? <PageState kind="loading" /> : loadError ? <PageState kind="error" description={loadError} onRetry={() => setAttempt(value => value + 1)} />
      : !result?.items.length ? <PageState kind="empty" title="Không tìm thấy tài khoản chủ hộ" description="Kiểm tra từ khóa, hoặc cấp tài khoản với vai trò Chủ hộ ở trang Quản lý tài khoản trước." />
      : <fieldset className="owner-options" disabled={busy}><legend>Chọn chủ hộ</legend>{result.items.map(account => <label key={account.id} className="owner-option">
          <input type="radio" name="owner" value={account.id} checked={selected?.id === account.id} onChange={() => { setSelected(account); setError('') }} />
          <span><strong>{account.fullName}</strong><span className="muted">{account.username} · {account.phone || 'Chưa có số điện thoại'}</span></span>
        </label>)}</fieldset>}
    <Pagination page={page + 1} pageSize={10} total={result?.totalElements || 0} disabled={busy || loading || !!loadError} onPageChange={value => setPage(value - 1)} />
    {!busy && <p className="ui-hint">Chưa có tài khoản? <Link to="/users" onClick={onClose}>Mở Quản lý tài khoản</Link> để cấp trước.</p>}
    {selected && <p role="status">Sẽ thêm <strong>{selected.fullName}</strong> ({selected.username}) làm chủ hộ căn {apartment.code}.</p>}
    {error && <p className="login-error" role="alert">{error}</p>}
    <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
      <Button disabled={!selected || loading || !!loadError} busy={busy} busyLabel="Đang lưu…" onClick={() => void assign()}>Xác nhận thêm chủ hộ</Button></div>
  </Modal>
}
