import { ActionButton } from '../../../components/ui/ActionButton'
import { ListPageLayout, StatCardGroup, DataTableCard, FilterBar, RowActions } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { StatCard } from '../../../components/ui/StatCard'
import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { AppIcon } from '../../../components/ui/AppIcon'
import { OwnRequestDetails } from '../components/OwnRequestDetails'
import { REQUEST_LABELS, REQUEST_TONES } from '../ownRequests'
import type { OwnRequest, OwnRequestsPage, RequestStatus } from '../ownRequests'

export function MyRequestsPage() {
  const [params, setParams] = useSearchParams()
  const status = params.get('status') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const [data, setData] = useState<OwnRequestsPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [detail, setDetail] = useState<OwnRequest | null>(null)
  const [cancel, setCancel] = useState<OwnRequest | null>(null)
  const [notice, setNotice] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null)
    api<OwnRequestsPage>(`/residence-requests/mine?${new URLSearchParams({ status, page: String(page) })}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) {
        if (page > 0 && page >= result.totalPages) { setParams({ ...(status ? { status } : {}), page: String(Math.max(0, result.totalPages - 1)) }, { replace: true }); return }
        setData(result)
      } })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được yêu cầu.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [status, page, attempt, setParams])
  const counts = data?.statistics
  const total = counts ? Object.values(counts).reduce((sum, value) => sum + value, 0) : null
  return <ListPageLayout>
    <PageHeader title="Yêu cầu của tôi" description="Theo dõi trạng thái xử lý các yêu cầu đã gửi." />
    {notice && <p className="profile-success" role="status">{notice}</p>}
    <StatCardGroup label="Thống kê yêu cầu" className="ui-stat-group--dense">
      <StatCard label="Tổng yêu cầu" value={total === null ? '—' : total.toLocaleString('vi-VN')} icon={<AppIcon name="requests" />} />
      {(Object.keys(REQUEST_LABELS) as RequestStatus[]).map(key => <StatCard key={key} label={REQUEST_LABELS[key]} value={counts ? counts[key].toLocaleString('vi-VN') : '—'} tone={REQUEST_TONES[key]} icon={<AppIcon name={key === 'PENDING' ? 'history' : key === 'APPROVED' ? 'approve' : 'reject'} />} />)}
    </StatCardGroup>
    <DataTableCard title="Danh sách yêu cầu" count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={<FilterBar onSubmit={event => event.preventDefault()}>
        <div className="ui-field"><label htmlFor="own-requests-status">Trạng thái</label>
          <SelectControl id="own-requests-status" className="ui-input" value={status} onChange={event => setParams(event.target.value ? { status: event.target.value } : {})}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(REQUEST_LABELS).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
          </SelectControl>
        </div>
        {status && <ActionButton action="clearFilters" variant="secondary" onClick={() => setParams({})}>Xóa bộ lọc</ActionButton>}
      </FilterBar>}>
      <Table caption="Danh sách yêu cầu của tôi" rows={data?.items || []} rowKey={item => item.id} loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)} columns={[
        { key: 'id', title: 'Mã yêu cầu', render: item => <strong>#{item.id}</strong> }, { key: 'type', title: 'Loại yêu cầu', render: item => item.requestType === 'ADD_RESIDENT' ? 'Thêm thành viên' : 'Cập nhật nhân khẩu' }, { key: 'name', title: 'Thành viên', render: item => item.residentName }, { key: 'date', title: 'Ngày gửi', render: item => formatDateTime(item.createdAt) }, { key: 'status', title: 'Trạng thái', render: item => <Badge tone={REQUEST_TONES[item.status]}>{REQUEST_LABELS[item.status]}</Badge> },
        { key: 'actions', title: 'Thao tác', render: item => <RowActions><ActionButton action="view" variant="secondary" aria-label={`Chi tiết yêu cầu #${item.id}`} onClick={() => setDetail(item)}>Chi tiết</ActionButton>{item.status === 'PENDING' && <ActionButton action="cancel" variant="secondary" aria-label={`Hủy yêu cầu #${item.id}`} onClick={() => setCancel(item)}>Hủy yêu cầu</ActionButton>}</RowActions> },
      ]} />
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={20} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => setParams({ ...(status ? { status } : {}), page: String(next - 1) })} />}
    </DataTableCard>
    {detail && <OwnRequestDetails request={detail} onClose={() => setDetail(null)} />}
    {cancel && <ConfirmDialog open title="Hủy yêu cầu" description={`Bạn muốn hủy yêu cầu #${cancel.id}? Yêu cầu đã hủy sẽ không được xét duyệt.`} confirmLabel="Hủy yêu cầu" onClose={() => setCancel(null)} onConfirm={async () => {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/residence-requests/${cancel.id}/cancel`, { method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: '{}' })
      setNotice('Đã hủy yêu cầu.'); setAttempt(value => value + 1)
    }} />}
  </ListPageLayout>
}
