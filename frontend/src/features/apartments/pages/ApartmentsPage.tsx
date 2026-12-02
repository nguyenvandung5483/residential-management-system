import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatArea, formatDate } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { PageState } from '../../../components/ui/PageState'
import { Pagination } from '../../../components/ui/Pagination'
import { PageHeader } from '../../../components/ui/PageHeader'
import { DropdownSelect } from '../../../components/ui/DropdownSelect'
import { StatCard } from '../../../components/ui/StatCard'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ApartmentForm } from '../components/ApartmentForm'
import { ApartmentIcon } from '../components/ApartmentIcon'
import type { Apartment, ApartmentPage } from '../types'
import '../apartments-list.css'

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
  const [statistics, setStatistics] = useState<{ total: number; occupied: number; vacant: number } | null>(null)
  const [statisticsError, setStatisticsError] = useState('')
  useEffect(() => {
    if (!canManage) return
    const controller = new AbortController()
    setStatistics(null)
    setStatisticsError('')
    api<{ total: number; occupied: number; vacant: number }>('/apartments/statistics', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setStatistics(result) })
      .catch(() => { if (!controller.signal.aborted) setStatisticsError('Không tải được thống kê căn hộ.') })
    return () => controller.abort()
  }, [canManage, attempt])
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
  return <div className="apartment-workspace apartment-list-page">
    <PageHeader eyebrow="QUẢN LÝ TÒA NHÀ" title={isResident ? 'Căn hộ của tôi' : 'Căn hộ'}
      description={isResident ? 'Xem thông tin căn hộ của hộ gia đình đang cư trú.' : 'Quản lý mã căn hộ, tầng, diện tích và tình trạng cư trú.'}
      actions={canManage && <Button onClick={() => { setNotice(''); setEditor({ apartment: null }) }}><ApartmentIcon name="plus" />Thêm căn hộ</Button>} />
    {canManage && <section className="apartment-statistics" aria-label="Thống kê toàn bộ căn hộ">
      {([{ key: 'total', label: 'Tổng căn hộ', icon: 'building', tone: 'primary' }, { key: 'occupied', label: 'Đang có hộ cư trú', icon: 'people', tone: 'success' }, { key: 'vacant', label: 'Căn hộ trống', icon: 'door', tone: 'neutral' }] as const).map(item =>
        <StatCard key={item.key} label={item.label} icon={<ApartmentIcon name={item.icon} />} tone={item.tone}
          value={statistics ? statistics[item.key].toLocaleString('vi-VN') : '—'} description="Thống kê toàn bộ tòa nhà" />)}
      {statisticsError && <p className="login-error" role="alert">{statisticsError} <Button variant="secondary" onClick={() => setAttempt(value => value + 1)}>Thử lại</Button></p>}
    </section>}
      {canManage && (
        <section className="panel apartment-list-filters" aria-labelledby="apartments-filter-title">
        <h2 id="apartments-filter-title">Bộ lọc và tìm kiếm</h2>
        <form className="apartments-filters" onSubmit={filter} noValidate>
          <div className="apartments-filter-fields">
            <Input id="apartments-search" label="Tìm theo mã căn hộ" value={search} maxLength={32} placeholder="Ví dụ: A101, 1205"
              aria-describedby="apartments-search-help" onChange={event => setSearch(event.target.value)} />
            <Input id="apartments-floor" label="Tầng" type="number" min={1} max={30} step={1} value={floorInput} placeholder="Tất cả tầng"
              error={filterError} onChange={event => { setFloorInput(event.target.value); setFilterError('') }} />
            <DropdownSelect label="Tình trạng ở" id="apartments-occupancy" value={occupancy}
              onValueChange={value => updateQuery({ occupancy: value, page: '0' })} options={[{value:'',label:'Tất cả tình trạng'},{value:'OCCUPIED',label:'Có hộ đang ở'},{value:'VACANT',label:'Còn trống'}]} />
            <DropdownSelect label="Sắp xếp" id="apartments-sort" value={sort}
              onValueChange={value => updateQuery({ sort: value, page: '0' })} options={[{value:'code,asc',label:'Mã căn A–Z'},{value:'floor,asc',label:'Tầng tăng dần'},{value:'area,desc',label:'Diện tích giảm dần'},{value:'createdAt,desc',label:'Mới nhất'}]} />
          </div>
          <div className="apartments-filter-footer">
            <p id="apartments-search-help" className="ui-hint">Có thể tìm bằng toàn bộ hoặc một phần mã căn hộ.</p>
            <div className="apartments-filter-actions">
              <Button variant="secondary" onClick={() => { setParams({}); setSearch(''); setFloorInput(''); setFilterError('') }}>Xóa bộ lọc</Button>
              <Button type="submit">Tìm kiếm</Button>
            </div>
          </div>
        </form>
        </section>
      )}
    <section className="panel apartments-panel" aria-labelledby="apartments-list-title">
      <div className="panel-heading"><h2 id="apartments-list-title">{isResident ? 'Thông tin căn hộ đang cư trú' : 'Danh sách căn hộ'}</h2>
        {!loading && !error && data && <span className="apartment-list-count">{data.totalElements.toLocaleString('vi-VN')} căn hộ{canManage ? ' theo bộ lọc' : ''}</span>}
      </div>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      {isResident && !loading && !error && !(data?.items.length) ? (
        <PageState kind="empty" title="Chưa có căn hộ đang cư trú" description="Tài khoản của bạn hiện chưa gắn với hộ gia đình đang cư trú tại căn hộ nào." />
      ) : <>
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>
      <Table caption="Thông tin căn hộ trong tòa nhà" rows={data?.items || []} rowKey={apartment => apartment.id} loading={loading} error={error}
        onRetry={() => setAttempt(value => value + 1)} columns={[
          { key: 'code', title: 'Mã căn hộ', render: apartment => <strong>{apartment.code}</strong> },
          { key: 'floor', title: 'Tầng', render: apartment => apartment.floor },
          { key: 'area', title: 'Diện tích', align: 'right', render: apartment => formatArea(apartment.area) },
          {
            key: 'occupied',
            title: 'Tình trạng ở',
            render: apartment => apartment.occupied && apartment.household
              ? <>
                <Badge tone="success">Có hộ đang ở</Badge>
              </>
              : <Badge tone="neutral">Còn trống</Badge>,
          },
          { key: 'head', title: 'Chủ hộ đang cư trú', render: apartment => apartment.occupied && apartment.household?.representative
            ? <><strong>{apartment.household.representative.fullName}</strong><div className="muted">{apartment.household.memberCount} nhân khẩu</div></>
            : '—' },
          { key: 'moveIn', title: 'Ngày chuyển vào', render: apartment => formatDate(apartment.household?.moveInDate) },
          { key: 'actions', title: 'Thao tác', render: apartment => <div className="apartment-row-actions">
            <Link className="apartment-list-action" aria-label={`Chi tiết căn hộ ${apartment.code}`} title="Chi tiết" to={detailUrl(apartment.id)}><ApartmentIcon name="eye" /><span>Chi tiết</span></Link>
            {canManage && <Button className="apartment-list-action" variant="secondary" title="Chỉnh sửa" aria-label={`Chỉnh sửa căn hộ ${apartment.code}`} onClick={() => { setNotice(''); setEditor({ apartment }) }}><ApartmentIcon name="pencil" /><span>Chỉnh sửa</span></Button>}</div> },
        ]} />
      </>}
      {canManage && !loading && !error && !!data?.totalElements && (
        <div className="apartments-pagination"><DropdownSelect label="Mỗi trang" id="apartments-page-size" value={String(size)}
          onValueChange={value => updateQuery({ size: value, page: '0' })} options={[{value:'10',label:'10 căn hộ'},{value:'20',label:'20 căn hộ'},{value:'50',label:'50 căn hộ'}]} />
          <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => updateQuery({ page: String(next - 1) })} /></div>
      )}
    </section>
    {editor && <ApartmentForm apartment={editor.apartment} onClose={() => setEditor(null)} onSaved={saved} />}
  </div>
}
