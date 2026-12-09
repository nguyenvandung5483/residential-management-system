import { ActionButton } from '../../../components/ui/ActionButton'
import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatArea, formatDate } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { PageHeader } from '../../../components/ui/PageHeader'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { HouseholdCreateModal } from '../../households/components/HouseholdCreateModal'
import { ResidenceEventsSection } from '../../households/components/ResidenceEventsSection'
import { ApartmentForm } from '../components/ApartmentForm'
import { AppIcon } from '../../../components/ui/AppIcon'
import type { ApartmentDetail } from '../types'
import '../apartment-detail.css'

type History = { id: string; headName: string | null; moveInDate: string | null; moveOutDate: string | null; current: boolean }

export function ApartmentDetailPage() {
  const { id } = useParams()
  const location = useLocation()
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const [data, setData] = useState<ApartmentDetail | null>(null)
  const [history, setHistory] = useState<History[]>([])
  const [historyLoading, setHistoryLoading] = useState(true)
  const [historyError, setHistoryError] = useState('')
  const [historyAttempt, setHistoryAttempt] = useState(0)
  const [eventReloadKey, setEventReloadKey] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [editing, setEditing] = useState(false)
  const [intakeOpen, setIntakeOpen] = useState(false)
  const [notice, setNotice] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null); setEditing(false); setIntakeOpen(false)
    api<ApartmentDetail>('/apartments/' + id, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof ApiError && cause.status === 403 ? 'Bạn không có quyền truy cập căn hộ này.' : cause instanceof Error ? cause.message : 'Không tải được căn hộ.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])

  useEffect(() => {
    if (!canManage || !data) return
    const controller = new AbortController()
    setHistoryLoading(true); setHistoryError(''); setHistory([])
    api<History[]>(`/apartments/${data.id}/residence-history`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setHistory(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setHistoryError(cause instanceof Error ? cause.message : 'Không tải được lịch sử.') })
      .finally(() => { if (!controller.signal.aborted) setHistoryLoading(false) })
    return () => controller.abort()
  }, [canManage, data, historyAttempt])

  const household = data?.household
  return <div className="apartment-workspace apartment-detail-page">
    <nav className="apartment-breadcrumb" aria-label="Đường dẫn">
      {canManage ? <Link to={`/apartments${location.search}`}><AppIcon name="back" />Danh sách căn hộ</Link> : <Link to="/dashboard"><AppIcon name="house" />Trang chủ</Link>}
      <span aria-hidden="true">/</span>
      <span aria-current="page">{data ? `Căn hộ ${data.code}` : 'Chi tiết'}</span>
    </nav>
    {loading ? <PageState kind="loading" title="Đang tải căn hộ…" /> : error ? <PageState kind="error" title="Không tải được căn hộ" description={error} onRetry={() => setAttempt(value => value + 1)} /> : data && <>
      <section className="apartment-detail-summary">
        <PageHeader eyebrow="QUẢN LÝ TÒA NHÀ" title={`Căn hộ ${data.code}`}
          description={canManage ? 'Thông tin căn hộ, hộ gia đình hiện tại và lịch sử cư trú.' : 'Thông tin căn hộ và hộ gia đình đang cư trú.'}
          actions={canManage && <ActionButton action="edit" variant="secondary" onClick={() => setEditing(true)}>Chỉnh sửa</ActionButton>} />
        <Badge tone={data.occupied ? 'success' : 'neutral'}>{data.occupied ? 'Đang có hộ cư trú' : 'Còn trống'}</Badge>
      </section>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <div className="apartment-detail-sections">
        <section className="panel" aria-labelledby="apartment-basic-title">
          <h2 id="apartment-basic-title" className="apartment-section-heading"><AppIcon name="building" />Thông tin căn hộ</h2>
          <dl className="apartment-basic-facts"><div><dt>Mã căn hộ</dt><dd>{data.code}</dd></div><div><dt>Tầng</dt><dd>{data.floor}</dd></div><div><dt>Diện tích</dt><dd>{formatArea(data.area)}</dd></div></dl>
        </section>
        <section className="panel" aria-labelledby="apartment-household-title">
          <h2 id="apartment-household-title" className="apartment-section-heading"><AppIcon name="people" />Hộ gia đình hiện tại</h2>
          {data.occupied && household ? <div className="apartment-current-household">
            <div className="apartment-head"><span className="apartment-head-avatar"><AppIcon name="people" /></span><div><h3>{household.representative?.fullName || 'Chưa có thông tin chủ hộ'}</h3><Badge>Chủ hộ</Badge></div></div>
            <dl className="apartment-household-facts"><div><dt>Số điện thoại</dt><dd>{household.representative?.phone || 'Chưa cập nhật'}</dd></div><div><dt>Số nhân khẩu</dt><dd>{household.memberCount} người</dd></div><div><dt>Ngày chuyển vào</dt><dd>{formatDate(household.moveInDate)}</dd></div></dl>
            {canManage && <Link className="ui-button ui-button--primary" to={`/households/${household.id}`}>Xem chi tiết hộ gia đình <AppIcon name="next" /></Link>}
          </div> : <div className="apartment-vacant-state"><span className="apartment-vacant-icon"><AppIcon name="vacant" /></span><div><h3>Căn hộ chưa có hộ gia đình</h3><p className="description">{canManage ? 'Tiếp nhận hộ gia đình mới để bắt đầu một đợt cư trú tại căn hộ này.' : 'Chưa có thông tin hộ gia đình đang cư trú tại căn hộ này.'}</p>{canManage && <Button onClick={() => { setNotice(''); setIntakeOpen(true) }}><AppIcon name="house" />Tiếp nhận hộ gia đình</Button>}</div></div>}
        </section>
        {canManage && <section className="panel" aria-labelledby="apartment-history-title">
          <h2 id="apartment-history-title" className="apartment-section-heading"><AppIcon name="history" />Lịch sử các đợt cư trú</h2>
          <p className="ui-hint">Các hộ gia đình đã và đang cư trú tại căn hộ. Những đợt đã chuyển đi vẫn được lưu để tra cứu lịch sử.</p>
          {!historyLoading && !historyError && !history.length ? <PageState kind="empty" title="Chưa có lịch sử cư trú" description="Căn hộ chưa có hộ gia đình được ghi nhận." /> : <Table caption="Các hộ gia đình đã cư trú tại căn hộ" rows={history} rowKey={row => row.id} loading={historyLoading} error={historyError} onRetry={() => setHistoryAttempt(value => value + 1)} columns={[
            { key: 'head', title: 'Chủ hộ', render: row => <strong>{row.headName || 'Chưa có thông tin'}</strong> },
            { key: 'in', title: 'Ngày chuyển vào', render: row => formatDate(row.moveInDate) },
            { key: 'out', title: 'Ngày chuyển đi', render: row => row.current ? 'Hiện tại' : row.moveOutDate ? formatDate(row.moveOutDate) : 'Chưa ghi nhận' },
            { key: 'state', title: 'Tình trạng', render: row => <Badge tone={row.current ? 'success' : 'neutral'}>{row.current ? 'Đang cư trú' : 'Đã chuyển đi'}</Badge> },
            { key: 'detail', title: 'Chi tiết', render: row => <Link className="apartment-link" to={`/households/${row.id}`} aria-label={`Xem chi tiết hộ ${row.headName || row.id}`}>Xem hộ gia đình <AppIcon name="next" /></Link> },
          ]} />}
        </section>}
        {canManage && (
          <ResidenceEventsSection
            title="Nhật ký biến động cư trú tại căn hộ"
            endpoint={`/apartments/${data.id}/events`}
            reloadKey={eventReloadKey}
            showResident
            emptyDescription="Chưa có biến động cư trú nào được ghi nhận tại căn hộ này."
          />
        )}
      </div>
      {editing && <ApartmentForm apartment={data} onClose={() => setEditing(false)} onSaved={() => { setEditing(false); setNotice('Đã cập nhật căn hộ.'); setAttempt(value => value + 1) }} />}
      {canManage && intakeOpen && !data.occupied && <HouseholdCreateModal initialApartmentId={data.id} initialApartmentCode={data.code} onClose={() => setIntakeOpen(false)} onCreated={() => { setIntakeOpen(false); setNotice('Đã tiếp nhận hộ gia đình.'); setAttempt(value => value + 1); setEventReloadKey(k => k + 1) }} />}
    </>}
  </div>
}
