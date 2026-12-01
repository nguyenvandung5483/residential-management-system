import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { HouseholdCreateModal } from '../components/HouseholdCreateModal'
import { HouseholdEditModal } from '../components/HouseholdEditModal'
import type { Household, HouseholdPage } from '../types'

export function HouseholdsPage() {
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const canIntake = admin || user?.role === 'STAFF'
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const status = params.get('status') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'code,asc'
  const createForApartmentId = params.get('createForApartmentId') || ''

  const [search, setSearch] = useState(q)
  const [data, setData] = useState<HouseholdPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [creating, setCreating] = useState(false)
  const [editing, setEditing] = useState<Household | null>(null)

  useEffect(() => { setSearch(q) }, [q])

  useEffect(() => {
    if (canIntake && createForApartmentId) {
      setCreating(true)
    }
  }, [canIntake, createForApartmentId])

  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [key, value] of Object.entries(values)) {
        if (value) next.set(key, value)
        else next.delete(key)
      }
      return next
    })
  }

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams({ q, status, page: String(page), size: String(size), sort })
    api<HouseholdPage>('/households?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => {
            const next = new URLSearchParams(current)
            next.set('page', String(Math.max(0, result.totalPages - 1)))
            return next
          }, { replace: true })
          return
        }
        setData(result)
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ gia đình.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, status, page, size, sort, attempt, setParams])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    updateQuery({ q: search.trim(), page: '0' })
  }

  function closeCreate() {
    setCreating(false)
    if (createForApartmentId) updateQuery({ createForApartmentId: '' })
  }

  return <>
    <section className="dashboard-intro apartments-intro">
      <div>
        <p className="eyebrow">QUẢN LÝ CƯ DÂN</p>
        <h1>Hộ gia đình</h1>
        <p className="description">Quản lý hộ gia đình, người đại diện và số thành viên hiện tại tại từng căn hộ.</p>
      </div>
      {canIntake && <Button onClick={() => { setNotice(''); setCreating(true) }}>Tạo hộ gia đình</Button>}
    </section>

    <section className="panel apartments-panel" aria-labelledby="households-list-title">
      <div className="panel-heading"><h2 id="households-list-title">Danh sách hộ gia đình</h2></div>
      <form className="apartments-filters" onSubmit={filter} noValidate>
        <Input id="households-search" label="Tìm kiếm" value={search} maxLength={120}
          placeholder="Mã hộ, mã căn hộ hoặc tên người đại diện"
          onChange={event => setSearch(event.target.value)} />
        <Button type="submit" variant="secondary">Tìm kiếm</Button>
        <div className="ui-field">
          <label htmlFor="households-status">Trạng thái</label>
          <select id="households-status" className="ui-input" value={status}
            onChange={event => updateQuery({ status: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang cư trú</option>
            <option value="INACTIVE">Đã chuyển đi</option>
          </select>
        </div>
        <div className="ui-field">
          <label htmlFor="households-sort">Sắp xếp</label>
          <select id="households-sort" className="ui-input" value={sort}
            onChange={event => updateQuery({ sort: event.target.value, page: '0' })}>
            <option value="code,asc">Mã hộ A–Z</option>
            <option value="createdAt,desc">Mới nhất</option>
            <option value="moveInDate,desc">Ngày chuyển vào mới nhất</option>
          </select>
        </div>
        <Button variant="secondary" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</Button>
      </form>

      {notice && <p className="profile-success" role="status">{notice}</p>}
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>

      <Table caption="Danh sách hộ gia đình trong tòa nhà" rows={data?.items || []} rowKey={row => row.id}
        loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)}
        columns={[
          { key: 'code', title: 'Mã hộ', render: row => <Link className="apartment-link" to={`/households/${row.id}`}>{row.code}</Link> },
          {
            key: 'apartment',
            title: 'Căn hộ',
            render: row => row.apartment
              ? <><Link className="apartment-link" to={`/apartments/${row.apartment.id}`}>{row.apartment.code}</Link><div className="muted">Tầng {row.apartment.floor}</div></>
              : 'Đã rời căn hộ',
          },
          { key: 'representative', title: 'Người đại diện', render: row => row.representative ? <strong>{row.representative.fullName}</strong> : 'Chưa có' },
          { key: 'phone', title: 'SĐT liên hệ', render: row => row.representative?.phone || 'Chưa có số điện thoại' },
          { key: 'memberCount', title: 'Số thành viên', align: 'right', render: row => row.memberCount },
          {
            key: 'status',
            title: 'Trạng thái',
            render: row => <Badge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{row.status === 'ACTIVE' ? 'Đang cư trú' : 'Đã chuyển đi'}</Badge>,
          },
          {
            key: 'actions',
            title: 'Thao tác',
            render: row => <div className="apartment-row-actions">
              <Link className="apartment-link" to={`/households/${row.id}`}>Chi tiết</Link>
              {admin && row.status === 'ACTIVE' && (
                <Button variant="secondary" aria-label={`Sửa hộ ${row.code}`} onClick={() => { setNotice(''); setEditing(row) }}>Sửa</Button>
              )}
            </div>,
          },
        ]} />

      <div className="apartments-pagination">
        <div className="ui-field">
          <label htmlFor="households-page-size">Mỗi trang</label>
          <select id="households-page-size" className="ui-input" value={size}
            onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
            <option value={10}>10 hộ gia đình</option>
            <option value={20}>20 hộ gia đình</option>
            <option value={50}>50 hộ gia đình</option>
          </select>
        </div>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error}
          onPageChange={next => updateQuery({ page: String(next - 1) })} />
      </div>
    </section>

    {creating && (
      <HouseholdCreateModal initialApartmentId={createForApartmentId} onClose={closeCreate}
        onCreated={created => {
          closeCreate()
          navigate(`/households/${created.id}`, { state: { notice: `Đã tạo hộ gia đình ${created.code}.` } })
        }} />
    )}
    {editing && (
      <HouseholdEditModal household={editing} onClose={() => setEditing(null)}
        onSaved={updated => {
          setEditing(null)
          setNotice(`Đã cập nhật thông tin hộ ${updated.code}.`)
          setAttempt(value => value + 1)
        }} />
    )}
  </>
}
