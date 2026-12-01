import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDateTime } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'
import { PageState } from '../../../components/ui/PageState'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { ApartmentIcon } from '../../apartments/components/ApartmentIcon'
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
  return <div className="resident-workspace">
    <section className="dashboard-intro"><h1>Yêu cầu của tôi</h1><p className="description">Theo dõi trạng thái xử lý các yêu cầu đã gửi cho Ban quản trị.</p></section>
    {notice && <p className="profile-success" role="status">{notice}</p>}
    <section className="resident-request-statistics" aria-label="Thống kê yêu cầu">
      <article className="panel"><span>Tổng yêu cầu</span><strong>{total ?? '—'}</strong></article>
      {(Object.keys(REQUEST_LABELS) as RequestStatus[]).map(key => <article className={`panel request-stat--${key.toLowerCase()}`} key={key}><span>{REQUEST_LABELS[key]}</span><strong>{counts?.[key] ?? '—'}</strong></article>)}
    </section>
    <section className="panel"><div className="resident-request-filters" role="group" aria-label="Lọc theo trạng thái">
      {[['', 'Tất cả'], ...Object.entries(REQUEST_LABELS)].map(([key, label]) => <Button key={key} variant={status === key ? 'primary' : 'secondary'} aria-pressed={status === key} onClick={() => setParams(key ? { status: key } : {})}>{label}</Button>)}
    </div></section>
    <section className="panel"><h2 className="apartment-section-heading"><ApartmentIcon name="history" />Danh sách yêu cầu</h2>
      {error ? <PageState kind="error" title="Không tải được yêu cầu" description={error} onRetry={() => setAttempt(value => value + 1)} /> : <Table caption="Danh sách yêu cầu của tôi" rows={data?.items || []} rowKey={item => item.id} loading={loading} columns={[
        { key: 'id', title: 'Mã yêu cầu', render: item => <strong>#{item.id}</strong> }, { key: 'type', title: 'Loại yêu cầu', render: item => item.requestType === 'ADD_RESIDENT' ? 'Thêm thành viên' : 'Cập nhật nhân khẩu' }, { key: 'name', title: 'Thành viên', render: item => item.residentName }, { key: 'date', title: 'Ngày gửi', render: item => formatDateTime(item.createdAt) }, { key: 'status', title: 'Trạng thái', render: item => <Badge tone={REQUEST_TONES[item.status]}>{REQUEST_LABELS[item.status]}</Badge> },
        { key: 'actions', title: 'Thao tác', render: item => <div className="apartment-row-actions"><Button variant="secondary" onClick={() => setDetail(item)}><ApartmentIcon name="eye" />Chi tiết</Button>{item.status === 'PENDING' && <Button variant="secondary" onClick={() => setCancel(item)}>Hủy yêu cầu</Button>}</div> },
      ]} />}
      <Pagination page={page + 1} pageSize={20} total={data?.totalElements || 0} disabled={loading || !!error} onPageChange={next => setParams({ ...(status ? { status } : {}), page: String(next - 1) })} />
    </section>
    {detail && <OwnRequestDetails request={detail} onClose={() => setDetail(null)} />}
    {cancel && <ConfirmDialog open title="Hủy yêu cầu" description={`Bạn muốn hủy yêu cầu #${cancel.id}? Yêu cầu đã hủy sẽ không được xét duyệt.`} confirmLabel="Hủy yêu cầu" onClose={() => setCancel(null)} onConfirm={async () => {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/residence-requests/${cancel.id}/cancel`, { method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: '{}' })
      setNotice('Đã hủy yêu cầu.'); setAttempt(value => value + 1)
    }} />}
  </div>
}
