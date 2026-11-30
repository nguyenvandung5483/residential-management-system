import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatArea, formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ApartmentForm } from '../components/ApartmentForm'
import { AssignOwnerDialog } from '../components/AssignOwnerDialog'
import type { Apartment } from '../types'

export function ApartmentDetailPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const [data, setData] = useState<Apartment | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [editing, setEditing] = useState(false)
  const [addingOwner, setAddingOwner] = useState(false)
  const [notice, setNotice] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setNotFound(false)
    setData(null)
    setEditing(false)
    setAddingOwner(false)
    setNotice('')
    if (!id || !/^\d{1,19}$/.test(id)) { setNotFound(true); setLoading(false); return () => controller.abort() }
    api<Apartment>('/apartments/' + id, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (controller.signal.aborted) return
        if (cause instanceof ApiError && (cause.status === 404 || cause.status === 400)) setNotFound(true)
        else setError(cause instanceof Error ? cause.message : 'Không tải được căn hộ.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])
  return <>
    <Link className="apartment-back-link" to="/apartments">← Danh sách căn hộ</Link>
    {loading ? <PageState kind="loading" title="Đang tải căn hộ…" /> : notFound ? <PageState kind="empty" title="Không tìm thấy căn hộ" description="Căn hộ không tồn tại hoặc đường dẫn chưa đúng." />
      : error ? <PageState kind="error" title="Không tải được căn hộ" description={error} onRetry={() => setAttempt(value => value + 1)} /> : data && <>
      <section className="dashboard-intro apartments-intro"><div><p className="eyebrow">THÔNG TIN CĂN HỘ</p><h1>Căn hộ {data.code}</h1>
        <p className="description">Thông tin căn hộ và người chịu trách nhiệm thanh toán.</p></div>
        {user?.role === 'ADMIN' && <Button onClick={() => setEditing(true)}>Sửa căn hộ</Button>}</section>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <div className="dashboard-grid apartment-detail-grid">
        <section className="panel" aria-labelledby="apartment-details-title"><div className="panel-heading"><h2 id="apartment-details-title">Thông tin chung</h2>
          <Badge tone={data.status === 'ACTIVE' ? 'success' : 'neutral'}>{data.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng sử dụng'}</Badge></div>
          <dl className="account-details"><div><dt>Mã căn hộ</dt><dd>{data.code}</dd></div><div><dt>Tầng</dt><dd>{data.floor}</dd></div>
            <div><dt>Diện tích</dt><dd>{formatArea(data.area)}</dd></div><div><dt>Ngày tạo</dt><dd>{formatDateTime(data.createdAt)}</dd></div>
            <div><dt>Cập nhật gần nhất</dt><dd>{formatDateTime(data.updatedAt)}</dd></div></dl>
          {data.status === 'INACTIVE' && <p className="ui-hint">Căn hộ đã ngừng sử dụng. Thông tin vẫn được giữ để tra cứu.</p>}
        </section>
        <section className="panel" aria-labelledby="apartment-payer-title"><div className="panel-heading"><h2 id="apartment-payer-title">Người chịu phí</h2></div>
          <dl className="account-details"><div><dt>Họ và tên</dt><dd>{data.payerName || 'Chưa cập nhật'}</dd></div><div><dt>Số điện thoại</dt><dd>{data.payerPhone || 'Chưa cập nhật'}</dd></div>
            <div><dt>Địa chỉ liên hệ</dt><dd>{data.payerAddress || 'Chưa cập nhật'}</dd></div></dl>
          <p className="apartment-readiness"><Badge tone={data.billingReady ? 'success' : 'warning'}>{data.billingReady ? 'Đủ thông tin tính phí' : data.status === 'INACTIVE' ? 'Đã ngừng sử dụng' : 'Thiếu thông tin người chịu phí'}</Badge></p>
          {!data.billingReady && data.status === 'ACTIVE' && <p className="ui-hint">Cần bổ sung họ tên và số điện thoại người chịu phí trước khi phát hành hóa đơn.</p>}
        </section>
        <section className="panel apartment-household-panel" aria-labelledby="apartment-owner-title"><div className="panel-heading"><h2 id="apartment-owner-title">Chủ hộ</h2>
          {user?.role === 'ADMIN' && !data.owner && data.status === 'ACTIVE' && <Button onClick={() => setAddingOwner(true)}>Thêm chủ hộ</Button>}</div>
          {data.owner ? <dl className="account-details"><div><dt>Họ và tên</dt><dd>{data.owner.fullName}</dd></div>
            <div><dt>Tài khoản</dt><dd>{data.owner.username}</dd></div><div><dt>Số điện thoại</dt><dd>{data.owner.phone || 'Chưa cập nhật'}</dd></div>
            <div><dt>Trạng thái tài khoản</dt><dd>{data.owner.active ? 'Đang hoạt động' : 'Đã khóa'}</dd></div></dl>
            : <p className="description">Chưa thêm chủ hộ cho căn hộ này.{user?.role === 'ADMIN' && ' Tạo tài khoản Chủ hộ ở trang Quản lý tài khoản, sau đó tìm và chọn tại đây.'}</p>}
        </section>
        <section className="panel apartment-household-panel" aria-labelledby="apartment-household-title"><h2 id="apartment-household-title">Hộ gia đình và cư dân</h2>
          {user?.role !== 'OWNER' && <Link to={'/households?apartmentId=' + data.id}>Xem hộ gia đình và thành viên của căn hộ</Link>}</section>
      </div>
      {editing && <ApartmentForm apartment={data} onClose={() => setEditing(false)} onSaved={updated => { setData(updated); setEditing(false); setNotice('Đã cập nhật căn hộ.'); }} />}
      {addingOwner && <AssignOwnerDialog apartment={data} onClose={() => setAddingOwner(false)} onSaved={updated => { setData(updated); setAddingOwner(false); setNotice('Đã thêm chủ hộ.'); }} />}
    </>}
  </>
}
