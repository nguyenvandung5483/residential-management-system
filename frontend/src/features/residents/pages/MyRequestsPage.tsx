import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { DataTableCard, FilterBar, ListPageLayout, RowActions, SearchInput, StatCardGroup } from '../../../components/ui/ListPageLayout'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { PageHeader } from '../../../components/ui/PageHeader'
import { Pagination } from '../../../components/ui/Pagination'
import { Select } from '../../../components/ui/Select'
import { StatCard } from '../../../components/ui/StatCard'
import { Table } from '../../../components/ui/Table'
import { api } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { OwnRequestDetails } from '../components/OwnRequestDetails'
import {
  REQUEST_LABELS,
  REQUEST_TONES,
  REQUEST_TYPE_LABELS,
  REQUEST_TYPE_TONES,
} from '../ownRequests'
import type { OwnRequest, OwnRequestsPage, RequestStatus, RequestType } from '../ownRequests'

const REQUEST_TYPES = Object.keys(REQUEST_TYPE_LABELS) as RequestType[]

export function MyRequestsPage({ vehicleOnly = false, reloadKey = 0 }: { vehicleOnly?: boolean; reloadKey?: number }) {
  const requestTypes = vehicleOnly ? REQUEST_TYPES.filter(t => t === 'REGISTER_VEHICLE' || t === 'STOP_VEHICLE') : REQUEST_TYPES
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const requestType = params.get('requestType') || ''
  const q = params.get('q') || ''
  const linkedRequestId = params.get('requestId') || ''
  const openedNotification = useRef('')
  const page = Math.max(0, Number(params.get('page')) || 0)

  const [queryInput, setQueryInput] = useState(q)
  const [data, setData] = useState<OwnRequestsPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [detail, setDetail] = useState<OwnRequest | null>(null)
  const [cancel, setCancel] = useState<OwnRequest | null>(null)
  const [notice, setNotice] = useState('')

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null)
    api<OwnRequestsPage>(
      `/residence-requests/mine?${new URLSearchParams({ status, requestType, q, page: String(page), scope: vehicleOnly ? 'VEHICLE' : '' })}`,
      { signal: controller.signal },
    )
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          const next = new URLSearchParams(params)
          next.set('page', String(Math.max(0, result.totalPages - 1)))
          setParams(next, { replace: true })
          return
        }
        setData(result)
        const linked = result.items.find(request => request.id === linkedRequestId)
        if (linked && openedNotification.current !== linkedRequestId) { openedNotification.current = linkedRequestId; setDetail(linked) }
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được yêu cầu.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [status, requestType, q, page, attempt, params, setParams, vehicleOnly, reloadKey, linkedRequestId])

  function updateFilters(patch: Record<string, string>) {
    const next = new URLSearchParams(params)
    for (const [k, v] of Object.entries(patch)) {
      if (v) next.set(k, v)
      else next.delete(k)
    }
    if (!('page' in patch)) next.delete('page')
    setParams(next)
  }

  const counts = data?.statistics
  const total = counts ? Object.values(counts).reduce((sum, value) => sum + value, 0) : null
  const hasFilters = Boolean(status || requestType || q)

  return (
    <ListPageLayout>
      <PageHeader title={vehicleOnly ? 'Yêu cầu phương tiện của tôi' : 'Yêu cầu của tôi'} description="Theo dõi trạng thái xử lý và kết quả xét duyệt các yêu cầu đã gửi." />
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <StatCardGroup label="Thống kê yêu cầu" className="ui-stat-group--dense">
        <StatCard label="Tổng yêu cầu" value={total === null ? '—' : total.toLocaleString('vi-VN')} icon={<AppIcon name="requests" />} />
        {(Object.keys(REQUEST_LABELS) as RequestStatus[]).map(key => (
          <StatCard
            key={key}
            label={REQUEST_LABELS[key]}
            value={counts ? counts[key].toLocaleString('vi-VN') : '—'}
            tone={REQUEST_TONES[key]}
            icon={<AppIcon name={key === 'PENDING' ? 'clock' : key === 'APPROVED' ? 'approve' : key === 'CANCELLED' ? 'minusCircle' : 'reject'} />}
          />
        ))}
      </StatCardGroup>
      <DataTableCard
        title="Danh sách yêu cầu"
        count={!loading && !error && data ? data.totalElements : undefined}
        toolbar={
          <FilterBar onSubmit={e => { e.preventDefault(); updateFilters({ q: queryInput.trim() }) }}>
            <div className="ui-filter-fields">
              <SearchInput
                id="own-requests-search"
                label="Tìm kiếm"
                placeholder={vehicleOnly ? 'Biển số, lý do…' : 'Tên thành viên, biển số, lý do…'}
                value={queryInput}
                onChange={e => setQueryInput(e.target.value)}
              />
              <Select
                id="own-requests-status"
                label="Trạng thái"
                value={status}
                onChange={event => updateFilters({ status: event.target.value })}
              >
                <option value="">Tất cả trạng thái</option>
                {Object.entries(REQUEST_LABELS).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
              </Select>
              <Select
                id="own-requests-type"
                label="Loại yêu cầu"
                value={requestType}
                onChange={event => updateFilters({ requestType: event.target.value })}
              >
                <option value="">Tất cả loại yêu cầu</option>
                {requestTypes.map(type => <option key={type} value={type}>{REQUEST_TYPE_LABELS[type]}</option>)}
              </Select>
            </div>
            <div className="ui-filter-actions">
              <ActionButton action="search" type="submit" variant="secondary">Tìm kiếm</ActionButton>
              {hasFilters && (
                <ActionButton action="clearFilters" variant="secondary" onClick={() => { setQueryInput(''); setParams({}) }}>
                  Xóa lọc
                </ActionButton>
              )}
            </div>
          </FilterBar>
        }
      >
        <Table
          caption="Danh sách yêu cầu của tôi"
          rows={data?.items || []}
          rowKey={item => item.id}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(value => value + 1)}
          columns={[
            { key: 'id', title: 'Mã', render: item => <strong>#{item.id}</strong> },
            {
              key: 'type',
              title: 'Loại yêu cầu',
              render: item => (
                <Badge tone={REQUEST_TYPE_TONES[item.requestType] || 'neutral'}>
                  {REQUEST_TYPE_LABELS[item.requestType] || item.requestType}
                </Badge>
              ),
            },
            { key: 'name', title: 'Đối tượng', render: item => item.residentName || 'Toàn hộ gia đình' },
            { key: 'reason', title: 'Lý do', render: item => <div className="request-reason-cell">{item.reason || '—'}</div> },
            { key: 'date', title: 'Ngày gửi', render: item => formatDateTime(item.createdAt) },
            { key: 'status', title: 'Trạng thái', render: item => <Badge tone={REQUEST_TONES[item.status]}>{REQUEST_LABELS[item.status]}</Badge> },
            {
              key: 'actions',
              title: 'Thao tác',
              render: item => (
                <RowActions>
                  <ActionButton action="view" variant="secondary" aria-label={`Chi tiết yêu cầu #${item.id}`} onClick={() => setDetail(item)}>
                    Chi tiết
                  </ActionButton>
                  {item.status === 'PENDING' && (
                    <ActionButton action="cancel" variant="secondary" aria-label={`Hủy yêu cầu #${item.id}`} onClick={() => setCancel(item)}>
                      Hủy yêu cầu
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
            total={data?.totalElements || 0}
            disabled={loading || !!error}
            onPageChange={next => updateFilters({ page: String(next - 1) })}
          />
        )}
      </DataTableCard>
      {detail && <OwnRequestDetails request={detail} onClose={() => setDetail(null)} />}
      {cancel && (
        <ConfirmDialog
          open
          title="Hủy yêu cầu"
          description={`Bạn muốn hủy yêu cầu #${cancel.id}? Yêu cầu đã hủy sẽ không được xét duyệt.`}
          confirmLabel="Hủy yêu cầu"
          onClose={() => setCancel(null)}
          onConfirm={async () => {
            const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
            await api(`/residence-requests/${cancel.id}/cancel`, { method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: '{}' })
            setNotice('Đã hủy yêu cầu.')
            setAttempt(value => value + 1)
          }}
        />
      )}
    </ListPageLayout>
  )
}
