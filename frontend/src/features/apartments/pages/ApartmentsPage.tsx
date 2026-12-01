import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatArea } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { PageState } from '../../../components/ui/PageState'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ApartmentForm } from '../components/ApartmentForm'
import type { Apartment, ApartmentPage } from '../types'

export function ApartmentsPage() {
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const isResident = user?.role === 'RESIDENT'
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const floor = params.get('floor') || ''
  const occupancy = params.get('occupancy') || ''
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
    const query = new URLSearchParams({ q, occupancy, page: String(page), size: String(size), sort })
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
  }, [q, floor, occupancy, page, size, sort, attempt, setParams])
  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (floorInput && (!/^\d+$/.test(floorInput) || Number(floorInput) < 1 || Number(floorInput) > 30)) { setFilterError('Tầng là số nguyên từ 1 đến 30.'); return }
    setFilterError('')
    updateQuery({ q: search.trim(), floor: floorInput, page: '0' })
  }
  function saved(apartment: Apartment) {
    setNotice(`Đã ${editor?.apartment ? 'cập nhật' : 'thêm'} căn hộ ${apartment.code}.`)
    setEditor(null)
    setAttempt(value => value + 1)
  }
  return <>
    <section className="dashboard-intro apartments-intro"><div><p className="eyebrow">QUẢN LÝ TÒA NHÀ</p><h1>{isResident ? 'Căn hộ của tôi' : 'Căn hộ'}</h1>
      <p className="description">{isResident ? 'Xem thông tin căn hộ của hộ gia đình đang cư trú.' : 'Quản lý mã căn hộ, tầng, diện tích và tình trạng cư trú.'}</p></div>
      {canManage && <Button onClick={() => { setNotice(''); setEditor({ apartment: null }) }}>Thêm căn hộ</Button>}</section>
    <section className="panel apartments-panel" aria-labelledby="apartments-list-title">
      <div className="panel-heading"><h2 id="apartments-list-title">{isResident ? 'Thông tin căn hộ đang cư trú' : 'Danh sách căn hộ'}</h2></div>
      {canManage && (
        <form className="apartments-filters" onSubmit={filter} noValidate>
          <div className="apartments-filter-fields">
            <Input id="apartments-search" label="Tìm theo mã căn hộ" value={search} maxLength={32} placeholder="Ví dụ: A101, 1205"
              aria-describedby="apartments-search-help" onChange={event => setSearch(event.target.value)} />
            <Input id="apartments-floor" label="Tầng" type="number" min={1} max={30} step={1} value={floorInput} placeholder="Tất cả tầng"
              error={filterError} onChange={event => { setFloorInput(event.target.value); setFilterError('') }} />
            <div className="ui-field"><label htmlFor="apartments-occupancy">Tình trạng ở</label><select id="apartments-occupancy" className="ui-input" value={occupancy}
              onChange={event => updateQuery({ occupancy: event.target.value, page: '0' })}><option value="">Tất cả tình trạng</option><option value="OCCUPIED">Có hộ đang ở</option><option value="VACANT">Còn trống</option></select></div>
            <div className="ui-field"><label htmlFor="apartments-sort">Sắp xếp</label><select id="apartments-sort" className="ui-input" value={sort}
              onChange={event => updateQuery({ sort: event.target.value, page: '0' })}><option value="code,asc">Mã căn A–Z</option><option value="floor,asc">Tầng tăng dần</option><option value="area,desc">Diện tích giảm dần</option><option value="createdAt,desc">Mới nhất</option></select></div>
          </div>
          <div className="apartments-filter-footer">
            <p id="apartments-search-help" className="ui-hint">Có thể tìm bằng toàn bộ hoặc một phần mã căn hộ.</p>
            <div className="apartments-filter-actions">
              <Button variant="secondary" onClick={() => { setParams({}); setSearch(''); setFloorInput(''); setFilterError('') }}>Xóa bộ lọc</Button>
              <Button type="submit">Tìm kiếm</Button>
            </div>
          </div>
        </form>
      )}
      {notice && <p className="profile-success" role="status">{notice}</p>}
      {isResident && !loading && !error && !(data?.items.length) ? (
        <PageState kind="empty" title="Chưa có căn hộ đang cư trú" description="Tài khoản của bạn hiện chưa gắn với hộ gia đình đang cư trú tại căn hộ nào." />
      ) : <>
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>
      <Table caption="Thông tin căn hộ trong tòa nhà" rows={data?.items || []} rowKey={apartment => apartment.id} loading={loading} error={error}
        onRetry={() => setAttempt(value => value + 1)} columns={[
          { key: 'code', title: 'Mã căn hộ', render: apartment => <Link className="apartment-link" to={detailUrl(apartment.id)}>{apartment.code}</Link> },
          { key: 'floor', title: 'Tầng', render: apartment => apartment.floor },
          { key: 'area', title: 'Diện tích', render: apartment => formatArea(apartment.area) },
          {
            key: 'occupied',
            title: 'Tình trạng ở',
            render: apartment => apartment.occupied && apartment.household
              ? <>
                <Badge tone="success">Có hộ đang ở</Badge>
                <div className="muted">
                  {canManage
                    ? <Link className="apartment-link" to={'/households/' + apartment.household.id}>{apartment.household.code}</Link>
                    : apartment.household.code} ({apartment.household.memberCount} người)
                </div>
              </>
              : <Badge tone="neutral">Còn trống</Badge>,
          },
          { key: 'head', title: 'Chủ hộ đang cư trú', render: apartment => apartment.occupied && apartment.household?.representative
            ? <><strong>{apartment.household.representative.fullName}</strong><div className="muted">{apartment.household.representative.phone || 'Chưa có số điện thoại'}</div></>
            : 'Chưa có chủ hộ đang cư trú' },
          { key: 'actions', title: 'Thao tác', render: apartment => <div className="apartment-row-actions"><Link className="apartment-link" to={detailUrl(apartment.id)}>Chi tiết</Link>
            {canManage && <Button variant="secondary" aria-label={`Sửa căn hộ ${apartment.code}`} onClick={() => { setNotice(''); setEditor({ apartment }) }}>Sửa</Button>}</div> },
        ]} />
      </>}
      {canManage && (
        <div className="apartments-pagination"><div className="ui-field"><label htmlFor="apartments-page-size">Mỗi trang</label><select id="apartments-page-size" className="ui-input" value={size}
          onChange={event => updateQuery({ size: event.target.value, page: '0' })}><option value={10}>10 căn hộ</option><option value={20}>20 căn hộ</option><option value={50}>50 căn hộ</option></select></div>
          <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => updateQuery({ page: String(next - 1) })} /></div>
      )}
    </section>
    {editor && <ApartmentForm apartment={editor.apartment} onClose={() => setEditor(null)} onSaved={saved} />}
  </>
}
