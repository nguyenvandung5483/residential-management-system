import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatArea } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ApartmentForm } from '../components/ApartmentForm'
import type { Apartment, ApartmentPage } from '../types'

export function ApartmentsPage() {
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const floor = params.get('floor') || ''
  const status = params.get('status') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'code,asc'
  const [search, setSearch] = useState(q)
  const [floorInput, setFloorInput] = useState(floor)
  const [filterError, setFilterError] = useState('')
  const [data, setData] = useState<ApartmentPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ apartment: Apartment | null } | null>(null)
  useEffect(() => { setSearch(q); setFloorInput(floor); setFilterError('') }, [q, floor])
  const detailUrl = (id: string) => `/apartments/${id}${params.size ? `?${params}` : ''}`
  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }
      return next
    })
  }
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const query = new URLSearchParams({ q, status, page: String(page), size: String(size), sort })
    if (floor) query.set('floor', floor)
    api<ApartmentPage>('/apartments?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => { const next = new URLSearchParams(current); next.set('page', String(Math.max(0, result.totalPages - 1))); return next }, { replace: true })
          return
        }
        setData(result)
      })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được căn hộ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, floor, status, page, size, sort, attempt, setParams])
  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (floorInput && (!/^\d+$/.test(floorInput) || Number(floorInput) < 1 || Number(floorInput) > 100)) { setFilterError('Tầng là số nguyên từ 1 đến 100.'); return }
    setFilterError('')
    updateQuery({ q: search.trim(), floor: floorInput, page: '0' })
  }
  function saved(apartment: Apartment) {
    setNotice(`Đã ${editor?.apartment ? 'cập nhật' : 'thêm'} căn hộ ${apartment.code}.`)
    setEditor(null)
    setAttempt(value => value + 1)
  }
  return <>
    <section className="dashboard-intro apartments-intro"><div><p className="eyebrow">QUẢN LÝ TÒA NHÀ</p><h1>Căn hộ</h1>
      <p className="description">Tra cứu căn hộ, diện tích và thông tin người chịu phí.</p></div>
      {admin && <Button onClick={() => { setNotice(''); setEditor({ apartment: null }) }}>Thêm căn hộ</Button>}</section>
    <section className="panel apartments-panel" aria-labelledby="apartments-list-title">
      <div className="panel-heading"><h2 id="apartments-list-title">Danh sách căn hộ</h2></div>
      <form className="apartments-filters" onSubmit={filter} noValidate>
        <div className="apartments-filter-fields">
        <Input id="apartments-search" label="Tìm theo số phòng" value={search} maxLength={32} placeholder="Ví dụ: 101, A101"
          aria-describedby="apartments-search-help" onChange={event => setSearch(event.target.value)} />
        <Input id="apartments-floor" label="Tầng" type="number" min={1} max={100} step={1} value={floorInput} placeholder="Tất cả tầng"
          error={filterError} onChange={event => { setFloorInput(event.target.value); setFilterError('') }} />
        <div className="ui-field"><label htmlFor="apartments-status">Trạng thái</label><select id="apartments-status" className="ui-input" value={status}
          onChange={event => updateQuery({ status: event.target.value, page: '0' })}><option value="">Tất cả trạng thái</option><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Ngừng sử dụng</option></select></div>
        <div className="ui-field"><label htmlFor="apartments-sort">Sắp xếp</label><select id="apartments-sort" className="ui-input" value={sort}
          onChange={event => updateQuery({ sort: event.target.value, page: '0' })}><option value="code,asc">Số phòng A–Z</option><option value="floor,asc">Tầng tăng dần</option><option value="area,desc">Diện tích giảm dần</option><option value="createdAt,desc">Mới nhất</option></select></div>
        </div>
        <div className="apartments-filter-footer">
          <p id="apartments-search-help" className="ui-hint">Có thể tìm bằng toàn bộ hoặc một phần số phòng.</p>
          <div className="apartments-filter-actions">
            <Button variant="secondary" onClick={() => { setParams({}); setSearch(''); setFloorInput(''); setFilterError('') }}>Xóa bộ lọc</Button>
            <Button type="submit">Tìm kiếm</Button>
          </div>
        </div>
      </form>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>
      <Table caption="Thông tin căn hộ trong tòa nhà" rows={data?.items || []} rowKey={apartment => apartment.id} loading={loading} error={error}
        onRetry={() => setAttempt(value => value + 1)} columns={[
          { key: 'code', title: 'Số phòng', render: apartment => <Link className="apartment-link" to={detailUrl(apartment.id)}>{apartment.code}</Link> },
          { key: 'floor', title: 'Tầng', render: apartment => apartment.floor },
          { key: 'area', title: 'Diện tích', render: apartment => formatArea(apartment.area) },
          { key: 'status', title: 'Trạng thái', render: apartment => <Badge tone={apartment.status === 'ACTIVE' ? 'success' : 'neutral'}>{apartment.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng sử dụng'}</Badge> },
          {
            key: 'occupied',
            title: 'Cư trú',
            render: apartment => apartment.occupied && apartment.household
              ? <>
                <Badge tone="success">Có hộ đang ở</Badge>
                <div className="muted"><Link className="apartment-link" to={'/households/' + apartment.household.id}>{apartment.household.code}</Link> ({apartment.household.memberCount} người)</div>
              </>
              : <Badge tone="neutral">Còn trống</Badge>,
          },
          { key: 'payer', title: 'Người chịu phí', render: apartment => <><div>{apartment.payerName || 'Chưa cập nhật'}</div><div className="muted">{apartment.payerPhone || 'Chưa có số điện thoại'}</div></> },
          { key: 'head', title: 'Chủ hộ đang cư trú', render: apartment => apartment.occupied && apartment.household?.representative
            ? <><strong>{apartment.household.representative.fullName}</strong><div className="muted">{apartment.household.representative.phone || 'Chưa có số điện thoại'}</div></>
            : 'Chưa có chủ hộ đang cư trú' },
          { key: 'actions', title: 'Thao tác', render: apartment => <div className="apartment-row-actions"><Link className="apartment-link" to={detailUrl(apartment.id)}>Chi tiết</Link>
            {admin && <Button variant="secondary" aria-label={`Sửa căn hộ ${apartment.code}`} onClick={() => { setNotice(''); setEditor({ apartment }) }}>Sửa</Button>}</div> },
        ]} />
      <div className="apartments-pagination"><div className="ui-field"><label htmlFor="apartments-page-size">Mỗi trang</label><select id="apartments-page-size" className="ui-input" value={size}
        onChange={event => updateQuery({ size: event.target.value, page: '0' })}><option value={10}>10 căn hộ</option><option value={20}>20 căn hộ</option><option value={50}>50 căn hộ</option></select></div>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => updateQuery({ page: String(next - 1) })} /></div>
    </section>
    {editor && <ApartmentForm apartment={editor.apartment} onClose={() => setEditor(null)} onSaved={saved} />}
  </>
}
