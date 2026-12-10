import { useAuth } from '../../auth/hooks/AuthProvider'
import { useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, RowActions, SearchInput } from '../../../components/ui/ListPageLayout'
import { Modal } from '../../../components/ui/Modal'
import { PageHeader } from '../../../components/ui/PageHeader'
import { Pagination } from '../../../components/ui/Pagination'
import { Select } from '../../../components/ui/Select'
import { Table } from '../../../components/ui/Table'
import { api, ApiError } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatDate, formatDateTime, maskIdentityNumber } from '../../../lib/format'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import type { HouseholdPage } from '../../households/types'
import {
  EFFECTIVE_STATE_LABELS,
  EFFECTIVE_STATE_TONES,
  GENDER_LABELS,
  REGISTRATION_TYPE_LABELS,
  REGISTRATION_TYPE_TONES,
  todayIsoVietnam,
} from '../types'
import type {
  Gender,
  RegistrationType,
  ResidenceRegistration,
  ResidenceRegistrationPage,
  ResidentPage,
} from '../types'

import { householdReturnTo } from '../../households/householdNavigation'

const STATE_OPTIONS = ['EFFECTIVE', 'UPCOMING', 'EXPIRED', 'ENDED', 'CANCELLED'] as const

export function ResidenceRegistrationsPage() {
  const { user: exportUser } = useAuth()
  const today = todayIsoVietnam()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const householdId = params.get('householdId') || ''
  const returnTo = householdReturnTo(params.get('returnTo'))
  function finishLinkedAction() {
    if (returnTo) { navigate(returnTo); return }
    setParams(current => { const next = new URLSearchParams(current); next.delete('action'); next.delete('registrationId'); return next }, { replace: true })
  }
  const q = params.get('q') || ''
  const registrationType = params.get('registrationType') || ''
  const effectiveState = params.get('effectiveState') || ''
  const asOfDate = params.get('asOfDate') || today
  const page = Math.max(0, Number(params.get('page')) || 0)

  const [queryInput, setQueryInput] = useState(q)
  const [data, setData] = useState<ResidenceRegistrationPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [attempt, setAttempt] = useState(0)

  const [detail, setDetail] = useState<ResidenceRegistration | null>(null)
  const [ending, setEnding] = useState<ResidenceRegistration | null>(null)
  const [createOpen, setCreateOpen] = useState(params.get('action') === 'create')
  const linkedRegistrationId = params.get('registrationId') || ''
  useEffect(() => {
    if (!/^\d+$/.test(linkedRegistrationId)) return
    const controller = new AbortController()
    api<ResidenceRegistration>(`/residence-registrations/${linkedRegistrationId}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setDetail(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ cư trú.') })
    return () => controller.abort()
  }, [linkedRegistrationId])

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    const searchParams = new URLSearchParams({
      q,
      registrationType,
      householdId,
      effectiveState,
      asOfDate,
      page: String(page),
      size: '20',
      sort: 'createdAt,desc',
    })
    api<ResidenceRegistrationPage>(`/residence-registrations?${searchParams}`, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          const next = new URLSearchParams(params)
          next.set('page', String(Math.max(0, result.totalPages - 1)))
          setParams(next, { replace: true })
          return
        }
        setData(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách đăng ký cư trú.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, householdId, registrationType, effectiveState, asOfDate, page, attempt, params, setParams])

  function updateFilters(patch: Record<string, string>) {
    const next = new URLSearchParams(params)
    for (const [k, v] of Object.entries(patch)) {
      if (v) next.set(k, v)
      else next.delete(k)
    }
    if (!('page' in patch)) next.delete('page')
    setParams(next)
  }

  const hasFilters = Boolean(q || registrationType || effectiveState || (asOfDate && asOfDate !== today))

  async function exportExcel() {
    const rows = await fetchAllPages<ResidenceRegistration>(p => {
      const searchParams = new URLSearchParams({
        q,
        registrationType,
        householdId,
        effectiveState,
        asOfDate,
        page: String(p),
        size: '100',
        sort: 'createdAt,desc',
      })
      return api<ResidenceRegistrationPage>(`/residence-registrations?${searchParams}`)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng hồ sơ đăng ký', value: rows.length }, { label: 'Còn hiệu lực', value: rows.filter(row => row.effectiveState === 'EFFECTIVE').length }, { label: 'Thường trú', value: rows.filter(row => row.registrationType === 'PERMANENT_RESIDENCE').length }, { label: 'Tạm trú', value: rows.filter(row => row.registrationType === 'TEMPORARY_RESIDENCE').length }, { label: 'Tạm vắng', value: rows.filter(row => row.registrationType === 'TEMPORARY_ABSENCE').length }],
      reportTitle: 'Danh sách đăng ký cư trú',
      filters: { 'Từ khóa': q, 'Loại đăng ký': registrationType ? REGISTRATION_TYPE_LABELS[registrationType as keyof typeof REGISTRATION_TYPE_LABELS] : 'Tất cả', 'Tình trạng': effectiveState ? EFFECTIVE_STATE_LABELS[effectiveState as keyof typeof EFFECTIVE_STATE_LABELS] : 'Tất cả', 'Hiệu lực tại ngày': asOfDate, 'Sắp xếp': describeExcelSort('createdAt,desc') },
      fileName: 'danh-sach-dang-ky-cu-tru',
      sheetName: 'DangKyCuTru',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Nhân khẩu', value: r => r.residentName, width: 24 },
        { header: 'Số CCCD', value: r => r.residentIdentityNumber, width: 16 },
        { header: 'Căn hộ', value: r => r.apartmentCode, width: 12 },
        { header: 'Loại đăng ký', value: r => REGISTRATION_TYPE_LABELS[r.registrationType], width: 16 },
        { header: 'Từ ngày', value: r => r.startDate, width: 14 },
        { header: 'Đến ngày', value: r => (r.endDate || 'Không xác định'), width: 18 },
        { header: 'Tình trạng', value: r => EFFECTIVE_STATE_LABELS[r.effectiveState], width: 16 },
        { header: 'Địa chỉ / Nơi đến', value: r => r.addressOrDestination || '—', width: 26 },
        { header: 'Lý do', value: r => r.reason, width: 28 },
      ],
      rows,
    })
  }

  return (
    <ListPageLayout>
      <PageHeader
        title="Đăng ký cư trú"
        description="Quản lý hồ sơ thường trú, tạm trú và khai báo tạm vắng toàn khu chung cư."
        actions={
          <>

            <Button onClick={() => { setNotice(''); setCreateOpen(true) }}>
              <AppIcon name="plus" />Tạo đăng ký cư trú
            </Button>
          </>
        }
      />
      {notice && <p className="profile-success" role="status">{notice}</p>}

      <DataTableCard
      
        title="Danh sách hồ sơ đăng ký"
        count={!loading && !error && data ? data.totalElements : undefined}
        toolbar={
          <FilterBar onSubmit={e => { e.preventDefault(); updateFilters({ q: queryInput.trim() }) }}>
            <div className="ui-filter-fields ui-filter-fields--four">
              <SearchInput
                id="reg-search"
                label="Tìm kiếm"
                placeholder="Tên cư dân, CCCD, căn hộ, nơi đến…"
                value={queryInput}
                onChange={e => setQueryInput(e.target.value)}
              />
              <Select
                id="reg-type-filter"
                label="Loại đăng ký"
                value={registrationType}
                onChange={e => updateFilters({ registrationType: e.target.value })}
              >
                <option value="">Tất cả loại</option>
                {(Object.keys(REGISTRATION_TYPE_LABELS) as RegistrationType[]).map(type => (
                  <option key={type} value={type}>{REGISTRATION_TYPE_LABELS[type]}</option>
                ))}
              </Select>
              <Select
                id="reg-state-filter"
                label="Hiệu lực"
                value={effectiveState}
                onChange={e => updateFilters({ effectiveState: e.target.value })}
              >
                <option value="">Tất cả trạng thái</option>
                {STATE_OPTIONS.map(state => (
                  <option key={state} value={state}>{EFFECTIVE_STATE_LABELS[state]}</option>
                ))}
              </Select>
              <Input
                id="reg-asof-date"
                label="Xét hiệu lực tại ngày"
                type="date"
                value={asOfDate}
                onChange={e => updateFilters({ asOfDate: e.target.value || today })}
              />
            </div>
            <div className="ui-filter-actions">
              <ActionButton action="search" type="submit" variant="secondary">Tìm kiếm</ActionButton>
              {hasFilters && (
                <ActionButton
                  action="clearFilters"
                  variant="secondary"
                  onClick={() => { setQueryInput(''); setParams({}) }}
                >
                  Xóa lọc
                </ActionButton>
              )}
            <ExportExcelButton onExport={exportExcel} /></div>
          </FilterBar>
        }
      >
        <Table
          caption="Danh sách đăng ký thường trú, tạm trú và tạm vắng"
          rows={data?.items || []}
          rowKey={item => item.id}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(n => n + 1)}
          columns={[
            {
              key: 'resident',
              title: 'Nhân khẩu',
              render: row => (
                <div>
                  <strong className="ui-row-name">{row.residentName}</strong>
                  <div className="muted">{exportUser?.role === 'ADMIN' ? row.residentIdentityNumber || '—' : maskIdentityNumber(row.residentIdentityNumber)}</div>
                </div>
              ),
            },
            {
              key: 'apartment',
              title: 'Căn hộ',
              render: row => row.apartmentCode,
            },
            {
              key: 'type',
              title: 'Loại đăng ký',
              render: row => (
                <Badge tone={REGISTRATION_TYPE_TONES[row.registrationType]}>
                  {REGISTRATION_TYPE_LABELS[row.registrationType]}
                </Badge>
              ),
            },
            {
              key: 'period',
              title: 'Thời gian hiệu lực',
              render: row => (
                <div>
                  <div>Từ {formatDate(row.startDate)}</div>
                  <div className="muted">{row.endDate ? `Đến ${formatDate(row.endDate)}` : 'Không xác định thời hạn'}</div>
                </div>
              ),
            },
            {
              key: 'effectiveState',
              title: 'Tình trạng',
              render: row => (
                <Badge tone={EFFECTIVE_STATE_TONES[row.effectiveState]}>
                  {EFFECTIVE_STATE_LABELS[row.effectiveState]}
                </Badge>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: row => (
                <RowActions>
                  <ActionButton action="view" variant="secondary" aria-label={`Chi tiết đăng ký #${row.id}`} onClick={() => setDetail(row)}>
                    Chi tiết
                  </ActionButton>
                  {row.status === 'ACTIVE' && (
                    <ActionButton action="cancel" variant="secondary" aria-label={`Kết thúc đăng ký #${row.id}`} onClick={() => setEnding(row)}>
                      Kết thúc
                    </ActionButton>
                  )}
                </RowActions>
              ),
            },
          ]}
        />
        {!loading && !error && !!data?.totalElements && (
          <Pagination
            page={page + 1}
            pageSize={20}
            total={data.totalElements}
            onPageChange={next => updateFilters({ page: String(next - 1) })}
          />
        )}
      </DataTableCard>

      {detail && (
        <Modal open title={`Hồ sơ đăng ký #${detail.id}`} onClose={() => { setDetail(null); finishLinkedAction() }}>
          <div className="resident-modal-context">
            <div>
              <strong>{detail.residentName}</strong>
              <div className="muted">Căn hộ {detail.apartmentCode}</div>
            </div>
            <Badge tone={EFFECTIVE_STATE_TONES[detail.effectiveState]}>
              {EFFECTIVE_STATE_LABELS[detail.effectiveState]}
            </Badge>
          </div>
          <dl className="account-details">
            <div><dt>Số CCCD / Định danh</dt><dd>{detail.residentIdentityNumber || 'Chưa có'}</dd></div>
            <div><dt>Loại đăng ký</dt><dd>{REGISTRATION_TYPE_LABELS[detail.registrationType]}</dd></div>
            <div><dt>Từ ngày</dt><dd>{formatDate(detail.startDate)}</dd></div>
            <div><dt>Đến ngày</dt><dd>{detail.endDate ? formatDate(detail.endDate) : 'Không xác định thời hạn'}</dd></div>
            <div><dt>Địa chỉ / Nơi đến</dt><dd>{detail.addressOrDestination || 'Không ghi nhận'}</dd></div>
            <div><dt>Lý do</dt><dd>{detail.reason}</dd></div>
            <div><dt>Người ghi nhận</dt><dd>{detail.registeredByName}</dd></div>
            <div><dt>Thời điểm tạo</dt><dd>{formatDateTime(detail.createdAt)}</dd></div>
            {detail.endedByName && <div><dt>Người kết thúc</dt><dd>{detail.endedByName}</dd></div>}
          </dl>
          <div className="ui-modal-actions">
            {detail.status === 'ACTIVE' && (
              <ActionButton action="cancel" variant="secondary" onClick={() => { setEnding(detail); setDetail(null) }}>
                Kết thúc đăng ký
              </ActionButton>
            )}
            <Button onClick={() => { setDetail(null); finishLinkedAction() }}>Đóng</Button>
          </div>
        </Modal>
      )}

      {createOpen && (
        <CreateRegistrationModal
          fixedHouseholdId={householdId || undefined}
          onClose={() => { setCreateOpen(false); finishLinkedAction() }}
          onCreated={msg => {
            setCreateOpen(false)
            setNotice(msg)
            setAttempt(n => n + 1)
            finishLinkedAction()
          }}
        />
      )}

      {ending && (
        <EndRegistrationModal
          registration={ending}
          onClose={() => setEnding(null)}
          onEnded={() => {
            setEnding(null)
            setNotice('Đã kết thúc hồ sơ đăng ký cư trú.')
            setAttempt(n => n + 1)
            finishLinkedAction()
          }}
        />
      )}
    </ListPageLayout>
  )
}

function CreateRegistrationModal({
  fixedHouseholdId,
  onClose,
  onCreated,
}: {
  onClose: () => void
  onCreated: (message: string) => void
  fixedHouseholdId?: string
}) {
  const { user } = useAuth()
  const today = todayIsoVietnam()
  const [registrationType, setRegistrationType] = useState<RegistrationType>('TEMPORARY_RESIDENCE')
  const [subjectMode, setSubjectMode] = useState<'existing' | 'newGuest'>('existing')

  const [residents, setResidents] = useState<ResidentPage['items']>([])
  const [households, setHouseholds] = useState<HouseholdPage['items']>([])
  const [residentFilter, setResidentFilter] = useState('')
  const [residentId, setResidentId] = useState('')
  const [householdId, setHouseholdId] = useState(fixedHouseholdId || '')

  const [startDate, setStartDate] = useState(today)
  const [endDate, setEndDate] = useState(today)
  const [addressOrDestination, setAddressOrDestination] = useState('')
  const [reason, setReason] = useState('')

  const [guestFullName, setGuestFullName] = useState('')
  const [guestBirthDate, setGuestBirthDate] = useState('')
  const [guestGender, setGuestGender] = useState<Gender | ''>('')
  const [guestRelationship, setGuestRelationship] = useState('Khách tạm trú')
  const [guestIdentityNumber, setGuestIdentityNumber] = useState('')
  const [guestPhone, setGuestPhone] = useState('')
  const [guestNote, setGuestNote] = useState('')

  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      api<ResidentPage>('/residents?active=true&size=100&sort=fullName,asc' + (fixedHouseholdId ? '&householdId=' + encodeURIComponent(fixedHouseholdId) : ''), { signal: controller.signal }),
      fixedHouseholdId ? api<HouseholdPage['items'][number]>(`/households/${fixedHouseholdId}`, { signal: controller.signal }).then(household => ({ items: [household] })) : api<HouseholdPage>('/households?status=RESIDING&size=100&sort=moveInDate,desc', { signal: controller.signal }),
    ]).then(([resPage, hhPage]) => {
      if (controller.signal.aborted) return
      setResidents(resPage.items)
      setHouseholds(hhPage.items)
      if (resPage.items[0]) setResidentId(resPage.items[0].id)
      if (hhPage.items[0]) setHouseholdId(hhPage.items[0].id)
    }).catch(cause => {
      if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ / cư dân.')
    })
    return () => controller.abort()
  }, [fixedHouseholdId])

  const filteredResidents = useMemo(() => {
    const term = residentFilter.trim().toLowerCase()
    if (!term) return residents
    return residents.filter(r =>
      r.fullName.toLowerCase().includes(term)
      || r.apartmentCode.toLowerCase().includes(term)
      || (r.identityNumber || '').includes(term))
  }, [residents, residentFilter])

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setFields({}); setError('')
    const next: Record<string, string> = {}
    if (!startDate) next.startDate = 'Vui lòng nhập ngày bắt đầu.'
    if (registrationType !== 'PERMANENT_RESIDENCE' && !endDate) {
      next.endDate = 'Đăng ký tạm trú / tạm vắng bắt buộc có ngày kết thúc.'
    }
    if (endDate && startDate && endDate < startDate) {
      next.endDate = 'Ngày kết thúc không được nhỏ hơn ngày bắt đầu.'
    }
    if (!reason.trim()) next.reason = 'Vui lòng nhập lý do đăng ký.'

    const usingNewGuest = registrationType === 'TEMPORARY_RESIDENCE' && subjectMode === 'newGuest'
    if (!usingNewGuest && !residentId) next.residentId = 'Vui lòng chọn nhân khẩu.'
    if (usingNewGuest) {
      if (!householdId) next.householdId = 'Vui lòng chọn hộ gia đình tiếp nhận.'
      if (!guestFullName.trim()) next['newResident.fullName'] = 'Vui lòng nhập họ và tên.'
      if (!guestBirthDate) next['newResident.birthDate'] = 'Vui lòng nhập ngày sinh.'
      else if (guestBirthDate > today) next['newResident.birthDate'] = 'Ngày sinh không được ở tương lai.'
      if (!guestGender) next['newResident.gender'] = 'Vui lòng chọn giới tính.'
      const rel = guestRelationship.trim()
      if (!rel) next['newResident.relationship'] = 'Vui lòng nhập quan hệ với chủ hộ.'
      else if (rel.toLowerCase() === 'head' || rel.toLowerCase() === 'chủ hộ') {
        next['newResident.relationship'] = 'Nhân khẩu tạm trú mới không thể làm chủ hộ.'
      }
      if (!/^[0-9]{12}$/.test(guestIdentityNumber.trim())) {
        next['newResident.identityNumber'] = 'Số CCCD/định danh phải gồm đúng 12 chữ số.'
      }
    }

    if (Object.keys(next).length) { setFields(next); return }
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api('/residence-registrations', {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          householdId: usingNewGuest ? Number(householdId) : null,
          residentId: usingNewGuest ? null : Number(residentId),
          newResident: usingNewGuest
            ? {
                fullName: guestFullName.trim(),
                birthDate: guestBirthDate,
                gender: guestGender,
                relationship: guestRelationship.trim(),
                phone: guestPhone.trim() || null,
                identityNumber: guestIdentityNumber.trim(),
                note: guestNote.trim() || null,
              }
            : null,
          registrationType,
          startDate,
          endDate: endDate || null,
          addressOrDestination: addressOrDestination.trim() || null,
          reason: reason.trim(),
        }),
      })
      onCreated('Đã tạo hồ sơ đăng ký cư trú mới.')
    } catch (cause) {
      if (cause instanceof ApiError) {
        setError(cause.message)
        setFields(cause.fieldErrors)
      } else {
        setError(cause instanceof Error ? cause.message : 'Không tạo được đăng ký cư trú.')
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open title="Tạo hồ sơ đăng ký cư trú" busy={busy} onClose={onClose}>
      <form onSubmit={submit} noValidate aria-busy={busy}>
        {error && <p className="login-error" role="alert">{error}</p>}
      <Select
        id="create-reg-type"
        label="Loại đăng ký *"
        value={registrationType}
        disabled={busy}
        onChange={e => {
          const nextType = e.target.value as RegistrationType
          setRegistrationType(nextType)
          if (nextType !== 'TEMPORARY_RESIDENCE') setSubjectMode('existing')
          if (nextType === 'PERMANENT_RESIDENCE') setEndDate('')
          else if (!endDate) setEndDate(startDate || today)
        }}
      >
        <option value="PERMANENT_RESIDENCE">Đăng ký thường trú</option>
        <option value="TEMPORARY_RESIDENCE">Đăng ký tạm trú</option>
        <option value="TEMPORARY_ABSENCE">Khai báo tạm vắng</option>
      </Select>

      {registrationType === 'TEMPORARY_RESIDENCE' && (
        <Select
          id="create-reg-mode"
          label="Nguồn nhân khẩu *"
          value={subjectMode}
          disabled={busy}
          onChange={e => setSubjectMode(e.target.value as 'existing' | 'newGuest')}
        >
          <option value="existing">Nhân khẩu đang có trong hộ</option>
          <option value="newGuest">Tiếp nhận người tạm trú mới vào hộ</option>
        </Select>
      )}

      {!(registrationType === 'TEMPORARY_RESIDENCE' && subjectMode === 'newGuest') ? (
        <>
          <Input
            id="create-reg-resident-filter"
            label="Lọc nhanh nhân khẩu theo tên / căn hộ / CCCD"
            value={residentFilter}
            disabled={busy}
            onChange={e => {
              setResidentFilter(e.target.value)
              const first = residents.find(r =>
                r.fullName.toLowerCase().includes(e.target.value.trim().toLowerCase())
                || r.apartmentCode.toLowerCase().includes(e.target.value.trim().toLowerCase()))
              if (first) setResidentId(first.id)
            }}
          />
          <Select
            id="create-reg-resident"
            label="Nhân khẩu đang cư trú *"
            value={residentId}
            error={fields.residentId}
            disabled={busy}
            onChange={e => setResidentId(e.target.value)}
          >
            {filteredResidents.map(r => (
              <option key={r.id} value={r.id}>
                {r.fullName} — Căn {r.apartmentCode} ({user?.role === 'ADMIN' ? r.identityNumber || 'Chưa cập nhật CCCD' : maskIdentityNumber(r.identityNumber)})
              </option>
            ))}
          </Select>
        </>
      ) : (
        <>
          <Select
            id="create-reg-household"
            label="Hộ gia đình tiếp nhận *"
            value={householdId}
            error={fields.householdId}
            disabled={busy}
            onChange={e => setHouseholdId(e.target.value)}
          >
            {households.map(h => (
              <option key={h.id} value={h.id}>
                Căn {h.apartment.code} — Chủ hộ: {h.representative?.fullName || h.account?.fullName || 'Chưa ghi nhận'}
              </option>
            ))}
          </Select>
          <Input id="admin-guest-name" label="Họ và tên người tạm trú *" maxLength={120} value={guestFullName} error={fields['newResident.fullName']} disabled={busy} onChange={e => setGuestFullName(e.target.value)} />
          <Input id="admin-guest-dob" label="Ngày sinh *" type="date" max={today} value={guestBirthDate} error={fields['newResident.birthDate']} disabled={busy} onChange={e => setGuestBirthDate(e.target.value)} />
          <Select
            id="admin-guest-gender"
            label="Giới tính *"
            value={guestGender}
            error={fields['newResident.gender']}
            disabled={busy}
            onChange={e => setGuestGender(e.target.value as Gender | '')}
          >
            <option value="">Chọn giới tính</option>
            {(Object.keys(GENDER_LABELS) as Gender[]).map(g => <option key={g} value={g}>{GENDER_LABELS[g]}</option>)}
          </Select>
          <Input id="admin-guest-rel" label="Quan hệ với chủ hộ *" maxLength={60} value={guestRelationship} error={fields['newResident.relationship']} disabled={busy} onChange={e => setGuestRelationship(e.target.value)} />
          <Input id="admin-guest-cccd" label="Số CCCD / Định danh (12 số) *" maxLength={12} value={guestIdentityNumber} error={fields['newResident.identityNumber']} disabled={busy} onChange={e => setGuestIdentityNumber(e.target.value)} />
          <Input id="admin-guest-phone" label="Số điện thoại" type="tel" maxLength={20} value={guestPhone} error={fields['newResident.phone']} disabled={busy} onChange={e => setGuestPhone(e.target.value)} />
          <Input id="admin-guest-note" label="Ghi chú nhân khẩu" maxLength={255} value={guestNote} error={fields['newResident.note']} disabled={busy} onChange={e => setGuestNote(e.target.value)} />
        </>
      )}

      <Input id="create-reg-start" label="Từ ngày *" type="date" value={startDate} error={fields.startDate} disabled={busy} onChange={e => setStartDate(e.target.value)} />
      <Input
        id="create-reg-end"
        label={registrationType === 'PERMANENT_RESIDENCE' ? 'Đến ngày (tùy chọn)' : 'Đến ngày *'}
        type="date"
        value={endDate}
        error={fields.endDate}
        disabled={busy}
        onChange={e => setEndDate(e.target.value)}
      />
      <Input id="create-reg-address" label="Địa chỉ / Nơi đến" maxLength={255} value={addressOrDestination} error={fields.addressOrDestination} disabled={busy} onChange={e => setAddressOrDestination(e.target.value)} />
      <Input id="create-reg-reason" label="Lý do đăng ký *" maxLength={500} value={reason} error={fields.reason} disabled={busy} onChange={e => setReason(e.target.value)} />
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy bỏ</Button>
          <Button type="submit" busy={busy}>Lưu hồ sơ đăng ký</Button>
        </div>
      </form>
    </Modal>
  )
}

function EndRegistrationModal({
  registration,
  onClose,
  onEnded,
}: {
  registration: ResidenceRegistration
  onClose: () => void
  onEnded: () => void
}) {
  const [effectiveDate, setEffectiveDate] = useState(todayIsoVietnam())
  const [reason, setReason] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setFields({}); setError('')
    const next: Record<string, string> = {}
    if (!effectiveDate) next.effectiveDate = 'Vui lòng nhập ngày hiệu lực kết thúc.'
    if (!reason.trim()) next.reason = 'Vui lòng nhập lý do kết thúc.'
    if (Object.keys(next).length) { setFields(next); return }
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/residence-registrations/${registration.id}/end`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({ effectiveDate, reason: reason.trim() }),
      })
      onEnded()
    } catch (cause) {
      if (cause instanceof ApiError) {
        setError(cause.message)
        setFields(cause.fieldErrors)
      } else {
        setError(cause instanceof Error ? cause.message : 'Không kết thúc được đăng ký.')
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Kết thúc đăng ký #${registration.id}`} busy={busy} onClose={onClose}>
      <form onSubmit={submit} noValidate aria-busy={busy}>
        <div className="resident-modal-context">
          <strong>{registration.residentName}</strong>
          <span>{REGISTRATION_TYPE_LABELS[registration.registrationType]}</span>
          <span>Căn hộ {registration.apartmentCode}</span>
        </div>
        {error && <p className="login-error" role="alert">{error}</p>}
        <Input id="end-reg-date" label="Ngày hiệu lực kết thúc *" type="date" value={effectiveDate} error={fields.effectiveDate} disabled={busy} onChange={e => setEffectiveDate(e.target.value)} />
        <Input id="end-reg-reason" label="Lý do kết thúc *" maxLength={500} value={reason} error={fields.reason} disabled={busy} onChange={e => setReason(e.target.value)} />
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy bỏ</Button>
          <Button type="submit" busy={busy}>Xác nhận kết thúc</Button>
        </div>
      </form>
    </Modal>
  )
}
