import { useAuth } from '../../auth/hooks/AuthProvider'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, RowActions, SearchInput, StatCardGroup } from '../../../components/ui/ListPageLayout'
import { Modal } from '../../../components/ui/Modal'
import { PageHeader } from '../../../components/ui/PageHeader'
import { Pagination } from '../../../components/ui/Pagination'
import { Select } from '../../../components/ui/Select'
import { StatCard } from '../../../components/ui/StatCard'
import { Table } from '../../../components/ui/Table'
import { api, ApiError } from '../../../lib/api'
import { exportToExcel, fetchAllArrayPages } from '../../../lib/excelExport'
import { formatDateTime } from '../../../lib/format'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { RequestDetailsBody } from '../components/OwnRequestDetails'
import {
  parseRequestPayload,
  REQUEST_LABELS,
  REQUEST_TONES,
  REQUEST_TYPE_LABELS,
  REQUEST_TYPE_TONES,
} from '../ownRequests'
import type { OwnRequest, RequestStatus, RequestType } from '../ownRequests'
import { todayIsoVietnam } from '../types'

const REQUEST_TYPES = Object.keys(REQUEST_TYPE_LABELS) as RequestType[]

export function ResidenceRequestsPage({ vehicleOnly = false }: { vehicleOnly?: boolean }) {
  const requestTypes = vehicleOnly ? REQUEST_TYPES.filter(t => t === 'REGISTER_VEHICLE' || t === 'STOP_VEHICLE') : REQUEST_TYPES
  const { user: exportUser } = useAuth()
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const requestType = params.get('requestType') || ''
  const q = params.get('q') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)

  const [queryInput, setQueryInput] = useState(q)
  const [items, setItems] = useState<OwnRequest[]>([])
  const [stats, setStats] = useState<Record<RequestStatus, number> | null>(null)
  const [selectedRequest, setSelectedRequest] = useState<OwnRequest | null>(null)

  const [reviewNote, setReviewNote] = useState('')
  const [effectiveDate, setEffectiveDate] = useState('')
  const [repUsername, setRepUsername] = useState('')
  const [repPassword, setRepPassword] = useState('')
  const [repEmail, setRepEmail] = useState('')
  const [modalError, setModalError] = useState('')
  const [modalFields, setModalFields] = useState<Record<string, string>>({})

  const [attempt, setAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const sending = useRef(false)

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    const listParams = new URLSearchParams({
      scope: vehicleOnly ? 'VEHICLE' : '',
      status,
      requestType,
      q,
      page: String(page),
    })
    Promise.all([
      api<OwnRequest[]>(`/residence-requests?${listParams}`, { signal: controller.signal }),
      api<Record<RequestStatus, number>>('/residence-requests/statistics?scope=' + (vehicleOnly ? 'VEHICLE' : ''), { signal: controller.signal }),
    ])
      .then(([listData, statData]) => {
        if (controller.signal.aborted) return
        setItems(listData)
        setStats(statData)
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được yêu cầu.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [status, requestType, q, page, attempt, vehicleOnly])

  function updateFilters(patch: Record<string, string>) {
    const next = new URLSearchParams(params)
    for (const [k, v] of Object.entries(patch)) {
      if (v) next.set(k, v)
      else next.delete(k)
    }
    if (!('page' in patch)) next.delete('page')
    setParams(next)
  }

  const openReview = useCallback((item: OwnRequest) => {
    setSelectedRequest(item)
    setReviewNote('')
    setRepUsername('')
    setRepPassword('')
    setRepEmail('')
    setModalError('')
    setModalFields({})
    const parsed = parseRequestPayload(item)
    if (parsed.moveOutHousehold) {
      setEffectiveDate(parsed.moveOutHousehold.moveOutDate || todayIsoVietnam())
    } else if (parsed.changeRepresentative) {
      setEffectiveDate(parsed.changeRepresentative.effectiveDate || todayIsoVietnam())
    } else if (parsed.removeMember) {
      setEffectiveDate(parsed.removeMember.effectiveDate || todayIsoVietnam())
    } else {
      setEffectiveDate('')
    }
  }, [])

  const linkedRequestId = params.get('requestId') || ''
  const openedNotification = useRef('')
  useEffect(() => {
    if (!linkedRequestId) { openedNotification.current = ''; return }
    if (loading || openedNotification.current === linkedRequestId) return
    const item = items.find(request => request.id === linkedRequestId)
    if (item) { openedNotification.current = linkedRequestId; openReview(item) }
  }, [items, loading, linkedRequestId, openReview])

  async function submitDecision(approved: boolean) {
    if (!selectedRequest || sending.current) return
    setModalError(''); setModalFields({})

    if (!approved && !reviewNote.trim()) {
      setModalFields({ note: 'Vui lòng nhập lý do từ chối.' })
      return
    }

    if (approved && selectedRequest.requestType === 'CHANGE_REPRESENTATIVE') {
      const next: Record<string, string> = {}
      if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/.test(repUsername.trim())) {
        next['account.username'] = 'Tên đăng nhập gồm 3–64 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số.'
      }
      if (repPassword.length < 6) {
        next['account.password'] = 'Mật khẩu cần ít nhất 6 ký tự.'
      }
      if (Object.keys(next).length) {
        setModalFields(next)
        return
      }
    }

    sending.current = true
    setBusy(true); setNotice('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const body: Record<string, unknown> = {
        approved,
        note: reviewNote.trim() || null,
      }
      if (approved && effectiveDate) {
        body.effectiveDate = effectiveDate
      }
      if (approved && selectedRequest.requestType === 'CHANGE_REPRESENTATIVE') {
        body.account = {
          username: repUsername.trim(),
          password: repPassword,
          email: repEmail.trim() || null,
        }
      }
      await api(`/residence-requests/${selectedRequest.id}/review`, {
        method: 'PUT',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify(body),
      })
      setSelectedRequest(null)
      setNotice(approved ? 'Đã phê duyệt yêu cầu và cập nhật dữ liệu chính thức.' : 'Đã từ chối yêu cầu.')
      setAttempt(value => value + 1)
    } catch (cause) {
      if (cause instanceof ApiError) {
        setModalError(cause.message)
        setModalFields(cause.fieldErrors)
      } else {
        setModalError(cause instanceof Error ? cause.message : 'Không xử lý được yêu cầu.')
      }
    } finally {
      sending.current = false
      setBusy(false)
    }
  }

  const totalStats = stats ? Object.values(stats).reduce((sum, n) => sum + n, 0) : null
  const hasFilters = Boolean(status || requestType || q)

  async function exportExcel() {
    const rows = await fetchAllArrayPages<OwnRequest>(p => {
      const listParams = new URLSearchParams({ status, requestType, q, page: String(p), scope: vehicleOnly ? 'VEHICLE' : '' })
      return api<OwnRequest[]>(`/residence-requests?${listParams}`)
    }, 20)
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng yêu cầu', value: rows.length }, { label: 'Chờ duyệt', value: rows.filter(row => row.status === 'PENDING').length }, { label: 'Đã duyệt', value: rows.filter(row => row.status === 'APPROVED').length }, { label: 'Đã từ chối', value: rows.filter(row => row.status === 'REJECTED').length }],
      reportTitle: 'Danh sách yêu cầu nhân khẩu',
      filters: { 'Từ khóa': q, 'Trạng thái': status ? REQUEST_LABELS[status as RequestStatus] : 'Tất cả', 'Loại yêu cầu': requestType ? REQUEST_TYPE_LABELS[requestType as RequestType] : 'Tất cả', 'Sắp xếp': 'Ngày gửi mới nhất' },
      fileName: 'danh-sach-yeu-cau-nhan-khau',
      sheetName: 'YeuCauNhanKhau',
      columns: [
        { header: 'Căn hộ', value: r => r.apartmentCode || '—', width: 12 },
        { header: 'Chủ hộ / Người gửi', value: r => r.headName || r.requestedByName || '—', width: 24 },
        { header: 'Loại yêu cầu', value: r => REQUEST_TYPE_LABELS[r.requestType] || r.requestType, width: 22 },
        { header: 'Đối tượng', value: r => r.residentName || 'Toàn hộ gia đình', width: 24 },
        { header: 'Lý do', value: r => r.reason, width: 32 },
        { header: 'Ngày gửi', value: r => r.createdAt, width: 20 },
        { header: 'Trạng thái', value: r => REQUEST_LABELS[r.status] || r.status, width: 16 },
      ],
      rows,
    })
  }

  return (
    <ListPageLayout>
      <PageHeader
        title={vehicleOnly ? 'Yêu cầu phương tiện' : 'Yêu cầu cư dân'}
        description={vehicleOnly ? 'Kiểm tra và xét duyệt yêu cầu đăng ký hoặc ngừng gửi xe của các hộ gia đình.' : 'Kiểm tra, đối chiếu và xét duyệt yêu cầu của các hộ gia đình.'}
      />
      {notice && <p className="profile-success" role="status">{notice}</p>}

      <StatCardGroup label="Thống kê yêu cầu" className="ui-stat-group--dense">
        <StatCard
          label="Tổng yêu cầu"
          value={totalStats === null ? '—' : totalStats.toLocaleString('vi-VN')}
          icon={<AppIcon name="requests" />}
        />
        {(Object.keys(REQUEST_LABELS) as RequestStatus[]).map(key => (
          <StatCard
            key={key}
            label={REQUEST_LABELS[key]}
            value={stats ? stats[key].toLocaleString('vi-VN') : '—'}
            tone={REQUEST_TONES[key]}
            icon={<AppIcon name={key === 'PENDING' ? 'clock' : key === 'APPROVED' ? 'approve' : key === 'CANCELLED' ? 'minusCircle' : 'reject'} />}
          />
        ))}
      </StatCardGroup>

      <DataTableCard
      
        count={!loading && !error ? items.length : undefined}
        countLabel="kết quả trong trang"
        title="Danh sách yêu cầu"
        toolbar={
          <FilterBar onSubmit={e => { e.preventDefault(); updateFilters({ q: queryInput.trim() }) }}>
            <div className="ui-filter-fields">
              <SearchInput
                id="req-admin-search"
                label="Tìm kiếm"
                placeholder={vehicleOnly ? 'Biển số, căn hộ, chủ hộ, lý do…' : 'Căn hộ, thành viên, người gửi, lý do…'}
                value={queryInput}
                onChange={e => setQueryInput(e.target.value)}
              />
              <Select
                id="req-admin-status"
                label="Trạng thái"
                value={status}
                onChange={e => updateFilters({ status: e.target.value })}
              >
                <option value="">Tất cả trạng thái</option>
                {(Object.keys(REQUEST_LABELS) as RequestStatus[]).map(key => (
                  <option key={key} value={key}>{REQUEST_LABELS[key]}</option>
                ))}
              </Select>
              <Select
                id="req-admin-type"
                label="Loại yêu cầu"
                value={requestType}
                onChange={e => updateFilters({ requestType: e.target.value })}
              >
                <option value="">Tất cả loại yêu cầu</option>
                {requestTypes.map(type => (
                  <option key={type} value={type}>{REQUEST_TYPE_LABELS[type]}</option>
                ))}
              </Select>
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
          caption="Danh sách yêu cầu cư dân"
          rows={items}
          rowKey={item => item.id}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(value => value + 1)}
          columns={[
            { key: 'id', title: 'Mã', render: item => <strong>#{item.id}</strong> },
            {
              key: 'household',
              title: 'Căn hộ / Chủ hộ',
              render: item => (
                <div>
                  <strong>{item.apartmentCode || '—'}</strong>
                  <div className="muted">{item.headName || item.requestedByName || '—'}</div>
                </div>
              ),
            },
            {
              key: 'type',
              title: 'Loại yêu cầu',
              render: item => (
                <Badge tone={REQUEST_TYPE_TONES[item.requestType] || 'neutral'}>
                  {REQUEST_TYPE_LABELS[item.requestType] || item.requestType}
                </Badge>
              ),
            },
            {
              key: 'name',
              title: 'Đối tượng',
              render: item => <strong className="ui-row-name">{item.residentName || 'Toàn hộ gia đình'}</strong>,
            },
            {
              key: 'reason',
              title: 'Lý do',
              render: item => <div className="request-reason-cell">{item.reason || '—'}</div>,
            },
            {
              key: 'createdAt',
              title: 'Ngày gửi',
              render: item => formatDateTime(item.createdAt),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              render: item => (
                <Badge tone={REQUEST_TONES[item.status] || 'neutral'}>
                  {REQUEST_LABELS[item.status] || item.status}
                </Badge>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: item => (
                <RowActions>
                  <ActionButton
                    action="view"
                    variant="secondary"
                    aria-label={`Chi tiết yêu cầu #${item.id}`}
                    onClick={() => openReview(item)}
                  >
                    {item.status === 'PENDING' ? 'Xem & duyệt' : 'Chi tiết'}
                  </ActionButton>
                </RowActions>
              ),
            },
          ]}
        />
        {!loading && !error && (!!items.length || page > 0) && (
          <Pagination
            page={page + 1}
            pageSize={20}
            itemCount={items.length}
            hasNext={items.length === 20}
            disabled={busy}
            onPageChange={next => updateFilters({ page: String(next - 1) })}
          />
        )}
      </DataTableCard>

      {selectedRequest && (
        <Modal
          open
          title={`Yêu cầu #${selectedRequest.id}`}
          busy={busy}
          onClose={() => setSelectedRequest(null)}
        >
          <RequestDetailsBody request={selectedRequest} />
          {modalError && <p className="login-error" role="alert">{modalError}</p>}

          {selectedRequest.status === 'PENDING' ? (
            <>
              {(selectedRequest.requestType === 'REMOVE_RESIDENT'
                || selectedRequest.requestType === 'CHANGE_REPRESENTATIVE'
                || selectedRequest.requestType === 'MOVE_OUT_HOUSEHOLD') && (
                <Input
                  id="review-effective-date"
                  label={
                    selectedRequest.requestType === 'MOVE_OUT_HOUSEHOLD'
                      ? 'Ngày chuyển đi thực tế xác nhận *'
                      : 'Ngày hiệu lực xác nhận *'
                  }
                  type="date"
                  value={effectiveDate}
                  error={modalFields.effectiveDate || modalFields.moveOutDate}
                  hint={
                    selectedRequest.requestType === 'MOVE_OUT_HOUSEHOLD'
                      ? 'Chỉ phê duyệt được khi ngày chuyển đi thực tế không ở tương lai.'
                      : undefined
                  }
                  disabled={busy}
                  onChange={e => setEffectiveDate(e.target.value)}
                />
              )}

              {selectedRequest.requestType === 'CHANGE_REPRESENTATIVE' && (
                <fieldset className="resident-form-group" disabled={busy}>
                  <legend>Cấp tài khoản đăng nhập cho chủ hộ mới</legend>
                  <div className="resident-form-grid">
                    <Input
                      id="review-rep-username"
                      label="Tên đăng nhập mới *"
                      maxLength={64}
                      value={repUsername}
                      error={modalFields['account.username']}
                      onChange={e => setRepUsername(e.target.value)}
                    />
                    <Input
                      id="review-rep-password"
                      label="Mật khẩu khởi tạo *"
                      type="password"
                      maxLength={72}
                      value={repPassword}
                      error={modalFields['account.password']}
                      onChange={e => setRepPassword(e.target.value)}
                    />
                    <Input
                      id="review-rep-email"
                      label="Email chủ hộ mới (tùy chọn)"
                      type="email"
                      maxLength={254}
                      value={repEmail}
                      error={modalFields['account.email']}
                      onChange={e => setRepEmail(e.target.value)}
                    />
                  </div>
                </fieldset>
              )}

              <Input
                id={`review-note-${selectedRequest.id}`}
                label="Ý kiến xét duyệt (chỉ bắt buộc khi từ chối)"
                maxLength={500}
                value={reviewNote}
                error={modalFields.note}
                disabled={busy}
                onChange={e => { setReviewNote(e.target.value); setModalFields(current => ({ ...current, note: '' })) }}
              />

              <div className="ui-modal-actions">
                <Button variant="secondary" disabled={busy} onClick={() => setSelectedRequest(null)}>
                  Đóng
                </Button>
                <ActionButton
                  action="reject"
                  variant="secondary"
                  disabled={busy || !reviewNote.trim()}
                  onClick={() => void submitDecision(false)}
                >
                  Từ chối
                </ActionButton>
                <ActionButton
                  action="approve"
                  disabled={busy}
                  onClick={() => void submitDecision(true)}
                >
                  Duyệt yêu cầu
                </ActionButton>
              </div>
            </>
          ) : (
            <div className="ui-modal-actions">
              <Button onClick={() => setSelectedRequest(null)}>Đóng</Button>
            </div>
          )}
        </Modal>
      )}
    </ListPageLayout>
  )
}
