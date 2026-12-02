import { ActionButton } from '../../../components/ui/ActionButton'
import { ListPageLayout, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { AppIcon } from '../../../components/ui/AppIcon'
import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import type { Apartment } from '../../apartments/types'
import { ResidentEventsModal } from '../../households/components/ResidenceEventsSection'
import { householdTitle } from '../../households/types'
import type { Household } from '../../households/types'
import { ResidentFormModal } from '../components/ResidentFormModal'
import { ResidentMoveOutModal } from '../components/ResidentMoveOutModal'
import { GENDER_LABELS } from '../types'
import type { Resident, ResidentPage } from '../types'

export function ResidentsPage() {
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const apartmentId = params.get('apartmentId') || ''
  const householdId = params.get('householdId') || ''
  const active = params.get('active') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const size = Number(params.get('size')) || 20
  const sort = params.get('sort') || 'fullName,asc'

  const [search, setSearch] = useState(q)
  const [apartments, setApartments] = useState<Apartment[]>([])
  const [households, setHouseholds] = useState<Household[]>([])
  const [data, setData] = useState<ResidentPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ resident: Resident | null } | null>(null)
  const [movingOutResident, setMovingOutResident] = useState<Resident | null>(null)
  const [eventsResident, setEventsResident] = useState<Resident | null>(null)

  useEffect(() => { setSearch(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      api<{ items: Apartment[] }>('/apartments?size=100&sort=code,asc', { signal: controller.signal }),
      api<{ items: Household[] }>('/households?size=100&sort=moveInDate,desc', { signal: controller.signal }),
    ])
      .then(([aptResult, hhResult]) => {
        if (!controller.signal.aborted) {
          setApartments(aptResult.items)
          setHouseholds(hhResult.items)
        }
      })
      .catch(() => {})
    return () => controller.abort()
  }, [])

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
    const query = new URLSearchParams({ q, page: String(page), size: String(size), sort })
    if (active) query.set('active', active)
    if (apartmentId) query.set('apartmentId', apartmentId)
    if (householdId) query.set('householdId', householdId)
    api<ResidentPage>('/residents?' + query, { signal: controller.signal })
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
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách nhân khẩu.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, apartmentId, householdId, active, page, size, sort, attempt, setParams])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    updateQuery({ q: search.trim(), page: '0' })
  }

  return <ListPageLayout>
    <PageHeader title="Nhân khẩu" description="Tra cứu nhân khẩu, hộ gia đình và tình trạng cư trú."
      actions={canManage && <Button onClick={() => { setNotice(''); setEditor({ resident: null }) }}><AppIcon name="addMember" />Thêm nhân khẩu</Button>} />
    <DataTableCard title="Danh sách nhân khẩu" count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={
      <FilterBar onSubmit={filter} noValidate>
        <div className="ui-filter-fields ui-filter-fields--many">
        <SearchInput id="residents-search" label="Tìm nhân khẩu" value={search} maxLength={120}
          placeholder="Họ tên, SĐT, CCCD hoặc mã căn"
          onChange={event => setSearch(event.target.value)} />
        <div className="ui-field">
          <label htmlFor="residents-apartment">Căn hộ</label>
          <SelectControl id="residents-apartment" className="ui-input" value={apartmentId}
            onChange={event => updateQuery({ apartmentId: event.target.value, page: '0' })}>
            <option value="">Tất cả căn hộ</option>
            {apartments.map(apt => <option key={apt.id} value={apt.id}>{apt.code} (Tầng {apt.floor})</option>)}
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-household">Hộ gia đình</label>
          <SelectControl id="residents-household" className="ui-input" value={householdId}
            onChange={event => updateQuery({ householdId: event.target.value, page: '0' })}>
            <option value="">Tất cả hộ</option>
            {households.map(hh => (
              <option key={hh.id} value={hh.id}>
                {householdTitle(hh)} — Căn {hh.apartment.code}{hh.active ? '' : ' (Đã chuyển đi)'}
              </option>
            ))}
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-active">Trạng thái</label>
          <SelectControl id="residents-active" className="ui-input" value={active}
            onChange={event => updateQuery({ active: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option>
            <option value="true">Đang cư trú</option>
            <option value="false">Đã rời hộ</option>
          </SelectControl>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-sort">Sắp xếp</label>
          <SelectControl id="residents-sort" className="ui-input" value={sort}
            onChange={event => updateQuery({ sort: event.target.value, page: '0' })}>
            <option value="fullName,asc">Họ tên A–Z</option>
            <option value="createdAt,desc">Mới nhất</option>
            <option value="birthDate,asc">Ngày sinh tăng dần</option>
          </SelectControl>
        </div>
        </div>
        <div className="ui-filter-actions"><Button type="submit">Tìm kiếm</Button>
        <ActionButton action="clearFilters" variant="secondary" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton>
        </div>
      </FilterBar>}>

      {notice && <p className="profile-success" role="status">{notice}</p>}
      <p className="ui-list-scroll-hint ui-list-scroll-hint--wide ui-hint">Cuộn ngang bảng để xem đầy đủ thông tin và thao tác.</p>

      <Table caption="Danh sách nhân khẩu trong tòa nhà" rows={data?.items || []} rowKey={row => row.id}
        loading={loading} error={error} onRetry={() => setAttempt(v => v + 1)}
        columns={[
          {
            key: 'fullName',
            title: 'Họ và tên',
            render: row => <><strong className="ui-row-name">{row.fullName}</strong>{row.representative && <span className="user-own-label">Chủ hộ</span>}</>,
          },
          { key: 'birthDate', title: 'Ngày sinh', render: row => formatDate(row.birthDate) },
          { key: 'gender', title: 'Giới tính', render: row => row.gender ? GENDER_LABELS[row.gender] : '—' },
          {
            key: 'apartment',
            title: 'Căn hộ',
            render: row => row.apartmentId && row.apartmentCode
              ? <Link className="apartment-link" to={`/apartments/${row.apartmentId}`}>{row.apartmentCode}</Link>
              : '—',
          },
          {
            key: 'household',
            title: 'Hộ gia đình',
            render: row => row.householdId ? (
              <Link className="apartment-link" to={`/households/${row.householdId}`}>
                {row.apartmentCode ? `Căn ${row.apartmentCode}` : `Hộ #${row.householdId}`}
                {row.householdMoveInDate ? ` (${formatDate(row.householdMoveInDate)})` : ''}
              </Link>
            ) : 'Chưa gắn hộ',
          },
          { key: 'relationship', title: 'Quan hệ', render: row => row.relationship === 'HEAD' ? 'Chủ hộ' : row.relationship },
          {
            key: 'contact',
            title: 'Liên hệ / CCCD',
            render: row => <><div>{row.phone || '—'}</div><div className="muted">{row.identityNumber ? '•'.repeat(Math.max(0, row.identityNumber.length - 4)) + row.identityNumber.slice(-4) : '—'}</div></>,
          },
          {
            key: 'active',
            title: 'Trạng thái',
            render: row => <Badge tone={row.active ? 'success' : 'neutral'}>{row.active ? 'Đang cư trú' : 'Đã rời hộ'}</Badge>,
          },
          {
            key: 'actions',
            title: 'Thao tác',
            render: row => {
              const isHead = row.representative || row.relationship === 'HEAD'
              return (
                <RowActions>
                  <ActionButton action="history" variant="secondary" aria-label={`Lịch sử của ${row.fullName}`}
                    onClick={() => setEventsResident(row)}>Lịch sử</ActionButton>
                  {row.householdId && <Link className="apartment-link" to={`/households/${row.householdId}`}><AppIcon name="house" />Xem hộ</Link>}
                  {canManage && row.active && (
                    <>
                      <ActionButton action="edit" variant="secondary" aria-label={`Sửa nhân khẩu ${row.fullName}`}
                        onClick={() => { setNotice(''); setEditor({ resident: row }) }}>Sửa</ActionButton>
                      <ActionButton action="moveOut" variant="danger"
                        disabled={isHead}
                        title={isHead ? 'Dùng Đổi chủ hộ hoặc Xác nhận cả hộ chuyển đi đối với Chủ hộ' : `Ghi nhận ${row.fullName} rời hộ / qua đời`}
                        aria-label={`Rời hộ ${row.fullName}`}
                        onClick={() => { setNotice(''); setMovingOutResident(row) }}>
                        Rời hộ
                      </ActionButton>
                    </>
                  )}
                </RowActions>
              )
            },
          },
        ]} />

      {!loading && !error && !!data?.totalElements && <>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error}
          onPageChange={next => updateQuery({ page: String(next - 1) })} sizeControl={<div className="ui-field">
          <label htmlFor="residents-page-size">Mỗi trang</label>
          <SelectControl id="residents-page-size" className="ui-input" value={size}
            onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
            <option value={10}>10 nhân khẩu</option>
            <option value={20}>20 nhân khẩu</option>
            <option value={50}>50 nhân khẩu</option>
          </SelectControl>
        </div>} />
      </>}
    </DataTableCard>

    {editor && (
      <ResidentFormModal resident={editor.resident} onClose={() => setEditor(null)}
        onSaved={saved => {
          setEditor(null)
          setNotice(editor.resident ? `Đã cập nhật thông tin nhân khẩu ${saved.fullName}.` : `Đã thêm nhân khẩu ${saved.fullName}.`)
          setAttempt(v => v + 1)
        }} />
    )}
    {movingOutResident && (
      <ResidentMoveOutModal resident={movingOutResident} onClose={() => setMovingOutResident(null)}
        onSaved={saved => {
          setMovingOutResident(null)
          setNotice(`Đã ghi nhận nhân khẩu ${saved.fullName} rời hộ / ngừng cư trú.`)
          setAttempt(v => v + 1)
        }} />
    )}
    {eventsResident && (
      <ResidentEventsModal
        residentId={eventsResident.id}
        residentName={eventsResident.fullName}
        onClose={() => setEventsResident(null)}
      />
    )}
  </ListPageLayout>
}
