import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { useAuth } from '../../auth/hooks/AuthProvider'
import type { Apartment } from '../../apartments/types'
import type { Household } from '../../households/types'
import { ResidentFormModal } from '../components/ResidentFormModal'
import { GENDER_LABELS, RESIDENT_STATUS_LABELS, RESIDENT_STATUS_TONES } from '../types'
import type { Resident, ResidentPage } from '../types'

export function ResidentsPage() {
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const apartmentId = params.get('apartmentId') || ''
  const householdId = params.get('householdId') || ''
  const status = params.get('status') || ''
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

  useEffect(() => { setSearch(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      api<{ items: Apartment[] }>('/apartments?size=100&sort=code,asc', { signal: controller.signal }),
      api<{ items: Household[] }>('/households?size=100&sort=code,asc', { signal: controller.signal }),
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
    const query = new URLSearchParams({ q, status, page: String(page), size: String(size), sort })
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
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách cư dân.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, apartmentId, householdId, status, page, size, sort, attempt, setParams])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    updateQuery({ q: search.trim(), page: '0' })
  }

  return <>
    <section className="dashboard-intro apartments-intro">
      <div>
        <p className="eyebrow">QUẢN LÝ CƯ DÂN</p>
        <h1>Cư dân</h1>
        <p className="description">Tra cứu danh sách cư dân theo họ tên, căn hộ, hộ gia đình và trạng thái cư trú.</p>
      </div>
      {admin && <Button onClick={() => { setNotice(''); setEditor({ resident: null }) }}>Thêm cư dân</Button>}
    </section>

    <section className="panel apartments-panel" aria-labelledby="residents-list-title">
      <div className="panel-heading"><h2 id="residents-list-title">Danh sách cư dân</h2></div>
      <form className="apartments-filters" onSubmit={filter} noValidate>
        <Input id="residents-search" label="Tìm cư dân" value={search} maxLength={120}
          placeholder="Họ tên, SĐT, CCCD, mã hộ hoặc mã căn"
          onChange={event => setSearch(event.target.value)} />
        <Button type="submit" variant="secondary">Tìm kiếm</Button>
        <div className="ui-field">
          <label htmlFor="residents-apartment">Căn hộ</label>
          <select id="residents-apartment" className="ui-input" value={apartmentId}
            onChange={event => updateQuery({ apartmentId: event.target.value, page: '0' })}>
            <option value="">Tất cả căn hộ</option>
            {apartments.map(apt => <option key={apt.id} value={apt.id}>{apt.code} (Tầng {apt.floor})</option>)}
          </select>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-household">Hộ gia đình</label>
          <select id="residents-household" className="ui-input" value={householdId}
            onChange={event => updateQuery({ householdId: event.target.value, page: '0' })}>
            <option value="">Tất cả hộ</option>
            {households.map(hh => <option key={hh.id} value={hh.id}>{hh.code}{hh.apartment ? ` — ${hh.apartment.code}` : ''}</option>)}
          </select>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-status">Trạng thái cư trú</label>
          <select id="residents-status" className="ui-input" value={status}
            onChange={event => updateQuery({ status: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option>
            <option value="RESIDING">Thường trú</option>
            <option value="TEMPORARY_RESIDENT">Tạm trú</option>
            <option value="TEMPORARY_ABSENT">Tạm vắng</option>
            <option value="MOVED_OUT">Đã chuyển đi</option>
          </select>
        </div>
        <div className="ui-field">
          <label htmlFor="residents-sort">Sắp xếp</label>
          <select id="residents-sort" className="ui-input" value={sort}
            onChange={event => updateQuery({ sort: event.target.value, page: '0' })}>
            <option value="fullName,asc">Họ tên A–Z</option>
            <option value="createdAt,desc">Mới nhất</option>
            <option value="dateOfBirth,asc">Ngày sinh tăng dần</option>
          </select>
        </div>
        <Button variant="secondary" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</Button>
      </form>

      {notice && <p className="profile-success" role="status">{notice}</p>}
      <p className="apartments-scroll-hint ui-hint">Vuốt ngang bảng để xem đầy đủ thông tin và thao tác.</p>

      <Table caption="Danh sách cư dân trong tòa nhà" rows={data?.items || []} rowKey={row => row.id}
        loading={loading} error={error} onRetry={() => setAttempt(v => v + 1)}
        columns={[
          {
            key: 'fullName',
            title: 'Họ và tên',
            render: row => <><strong>{row.fullName}</strong>{row.representative && <span className="user-own-label">Đại diện</span>}</>,
          },
          { key: 'dateOfBirth', title: 'Ngày sinh', render: row => formatDate(row.dateOfBirth) },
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
            render: row => row.householdId && row.householdCode
              ? <Link className="apartment-link" to={`/households/${row.householdId}`}>{row.householdCode}</Link>
              : 'Chưa gắn hộ',
          },
          { key: 'relationship', title: 'Quan hệ', render: row => row.relationship },
          {
            key: 'contact',
            title: 'Liên hệ / CCCD',
            render: row => <><div>{row.phone || 'Chưa có SĐT'}</div><div className="muted">{row.nationalId || 'Chưa có CCCD'}</div></>,
          },
          {
            key: 'status',
            title: 'Trạng thái cư trú',
            render: row => <Badge tone={RESIDENT_STATUS_TONES[row.status]}>{RESIDENT_STATUS_LABELS[row.status]}</Badge>,
          },
          {
            key: 'actions',
            title: 'Thao tác',
            render: row => <div className="apartment-row-actions">
              {row.householdId && <Link className="apartment-link" to={`/households/${row.householdId}`}>Xem hộ</Link>}
              {admin && row.status !== 'MOVED_OUT' && (
                <Button variant="secondary" aria-label={`Sửa cư dân ${row.fullName}`}
                  onClick={() => { setNotice(''); setEditor({ resident: row }) }}>Sửa</Button>
              )}
            </div>,
          },
        ]} />

      <div className="apartments-pagination">
        <div className="ui-field">
          <label htmlFor="residents-page-size">Mỗi trang</label>
          <select id="residents-page-size" className="ui-input" value={size}
            onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
            <option value={10}>10 cư dân</option>
            <option value={20}>20 cư dân</option>
            <option value={50}>50 cư dân</option>
          </select>
        </div>
        <Pagination page={page + 1} pageSize={size} total={data?.totalElements || 0} disabled={loading || !!error}
          onPageChange={next => updateQuery({ page: String(next - 1) })} />
      </div>
    </section>

    {editor && (
      <ResidentFormModal resident={editor.resident} onClose={() => setEditor(null)}
        onSaved={saved => {
          setEditor(null)
          setNotice(editor.resident ? `Đã cập nhật thông tin cư dân ${saved.fullName}.` : `Đã thêm cư dân ${saved.fullName}.`)
          setAttempt(v => v + 1)
        }} />
    )}
  </>
}
