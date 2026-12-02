import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { UserEditor } from '../components/UserEditor'
import type { ManagedUser, UserPage } from '../types'

type Action = { account: ManagedUser; kind: 'role' | 'status' }

export function UsersPage() {
  const { user, updateOwnName, clearSession } = useAuth()
  const [search, setSearch] = useState('')
  const [q, setQ] = useState('')
  const [role, setRole] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [size, setSize] = useState(20)
  const [sort, setSort] = useState('createdAt,desc')
  const [data, setData] = useState<UserPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [editor, setEditor] = useState<{ account: ManagedUser | null } | null>(null)
  const [action, setAction] = useState<Action | null>(null)
  const [targetRole, setTargetRole] = useState<ManagedUser['role']>('STAFF')
  const [notice, setNotice] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams({ q, role, status, page: String(page), size: String(size), sort })
    api<UserPage>('/users?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) { setPage(Math.max(0, result.totalPages - 1)); return }
        setData(result)
      })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được tài khoản.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, role, status, page, size, sort, attempt])
  function filter(event: FormEvent) { event.preventDefault(); setQ(search.trim()); setPage(0) }
  function saved(account: ManagedUser) {
    updateOwnName(account.id, account.fullName)
    setNotice(editor?.account ? 'Đã cập nhật thông tin tài khoản.' : 'Đã cấp tài khoản. Người dùng có thể đăng nhập bằng mật khẩu khởi tạo.')
    setEditor(null)
    setAttempt(value => value + 1)
  }
  async function confirmAction() {
    if (!action) return
    const { account, kind } = action
    const token = await api<{ headerName: string; token: string }>('/auth/csrf')
    const changed = await api<ManagedUser>(`/users/${account.id}/${kind}`, {
      method: 'PATCH', headers: { [token.headerName]: token.token },
      body: JSON.stringify(kind === 'role' ? { role: targetRole } : { active: !account.active }),
    })
    if (changed.id === String(user?.id) && (changed.role !== user?.role || !changed.active)) {
      clearSession('Tài khoản của bạn đã thay đổi quyền hoặc trạng thái. Vui lòng đăng nhập lại.')
      return
    }
    setNotice(kind === 'role' ? 'Đã đổi vai trò và thu hồi các phiên đăng nhập cũ.' : 'Đã cập nhật trạng thái tài khoản và thu hồi các phiên đăng nhập cũ.')
    setAttempt(value => value + 1)
  }
  const ownAction = action?.account.id === String(user?.id)
  return <>
    <section className="dashboard-intro users-intro"><div><p className="eyebrow">QUẢN TRỊ HỆ THỐNG</p><h1>Quản lý tài khoản</h1>
      <p className="description">Cấp tài khoản và quản lý quyền truy cập của ban quản lý, chủ hộ.</p></div>
      <Button onClick={() => { setNotice(''); setEditor({ account: null }) }}>Cấp tài khoản</Button></section>
    <section className="panel users-panel" aria-labelledby="users-list-title">
      <div className="panel-heading"><h2 id="users-list-title">Tài khoản nội bộ</h2></div>
      <form className="users-filters" onSubmit={filter}>
        <Input id="users-search" label="Tìm tài khoản" value={search} maxLength={120} placeholder="Tên đăng nhập hoặc họ tên"
          onChange={event => setSearch(event.target.value)} />
        <Button type="submit" variant="secondary">Tìm kiếm</Button>
        <div className="ui-field"><label htmlFor="users-role">Vai trò</label><SelectControl id="users-role" className="ui-input" value={user?.role === 'STAFF' ? 'RESIDENT' : role} disabled={user?.role === 'STAFF'}
          onChange={event => { setRole(event.target.value); setPage(0) }}><option value="">Tất cả vai trò</option><option value="ADMIN">ADMIN</option><option value="STAFF">STAFF</option><option value="RESIDENT">Cư dân</option></SelectControl></div>
        <div className="ui-field"><label htmlFor="users-status">Trạng thái</label><SelectControl id="users-status" className="ui-input" value={status}
          onChange={event => { setStatus(event.target.value); setPage(0) }}><option value="">Tất cả trạng thái</option><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Đã khóa</option></SelectControl></div>
        <div className="ui-field"><label htmlFor="users-sort">Sắp xếp</label><SelectControl id="users-sort" className="ui-input" value={sort}
          onChange={event => { setSort(event.target.value); setPage(0) }}><option value="createdAt,desc">Mới nhất</option><option value="username,asc">Tên đăng nhập A–Z</option><option value="fullName,asc">Họ tên A–Z</option></SelectControl></div>
      </form>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <p className="users-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>
      <Table caption="Danh sách tài khoản nội bộ" loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)}
        rows={data?.items || []} rowKey={account => account.id} columns={[
          { key: 'username', title: 'Tài khoản', render: account => <><strong>{account.username}</strong>{account.id === String(user?.id) && <span className="user-own-label">Bạn</span>}<div className="muted">{account.fullName}</div></> },
          { key: 'contact', title: 'Liên hệ', render: account => <><div>{account.email || 'Chưa có email'}</div><div className="muted">{account.phone || 'Chưa có số điện thoại'}</div></> },
          { key: 'role', title: 'Vai trò', render: account => <Badge>{account.role}</Badge> },
          { key: 'status', title: 'Trạng thái', render: account => <Badge tone={account.active ? 'success' : 'danger'}>{account.active ? 'Đang hoạt động' : 'Đã khóa'}</Badge> },
          { key: 'createdAt', title: 'Ngày tạo', render: account => formatDateTime(account.createdAt) },
          { key: 'actions', title: 'Thao tác', render: account => <div className="user-row-actions">
            <Button variant="secondary" aria-label={`Sửa thông tin ${account.username}`} onClick={() => { setNotice(''); setEditor({ account }) }}>Sửa</Button>
            {user?.role === 'ADMIN' && <Button variant="secondary" aria-label={`Đổi vai trò ${account.username}`} onClick={() => { setTargetRole(account.role === 'ADMIN' ? 'STAFF' : 'ADMIN'); setAction({ account, kind: 'role' }) }}>Đổi vai trò</Button>}
            <Button variant={account.active ? 'danger' : 'secondary'} aria-label={`${account.active ? 'Khóa' : 'Mở khóa'} ${account.username}`}
              onClick={() => setAction({ account, kind: 'status' })}>{account.active ? 'Khóa' : 'Mở khóa'}</Button>
          </div> },
        ]} />
      <div className="users-pagination"><div className="ui-field"><label htmlFor="users-page-size">Mỗi trang</label><SelectControl id="users-page-size" className="ui-input" value={size}
        onChange={event => { setSize(Number(event.target.value)); setPage(0) }}><option value={10}>10 tài khoản</option><option value={20}>20 tài khoản</option><option value={50}>50 tài khoản</option></SelectControl></div>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => setPage(next - 1)} /></div>
    </section>
    {editor && <UserEditor account={editor.account} onClose={() => setEditor(null)} onSaved={saved} />}
    <ConfirmDialog open={!!action} title={action?.kind === 'role' ? 'Xác nhận đổi vai trò' : action?.account.active ? 'Xác nhận khóa tài khoản' : 'Xác nhận mở khóa'}
      description={action ? (action.kind === 'role'
        ? `Đổi ${action.account.username} từ ${action.account.role} sang ${targetRole}?`
        : `${action.account.active ? 'Khóa' : 'Mở khóa'} tài khoản ${action.account.username}?`) + ' Các phiên đăng nhập cũ sẽ mất hiệu lực.' + (ownAction ? ' Bạn sẽ cần đăng nhập lại.' : '') : ''}
      confirmLabel="Xác nhận" danger={action?.kind === 'status' && action.account.active} onClose={() => setAction(null)} onConfirm={confirmAction}>
      {action?.kind === 'role' && <div className="ui-field"><label htmlFor="user-new-role">Vai trò mới</label><SelectControl id="user-new-role" className="ui-input" value={targetRole} onChange={event => setTargetRole(event.target.value as ManagedUser['role'])}>
        <option value="ADMIN">Quản trị viên</option><option value="STAFF">Nhân viên</option><option value="RESIDENT">Cư dân</option></SelectControl></div>}
    </ConfirmDialog>
  </>
}
