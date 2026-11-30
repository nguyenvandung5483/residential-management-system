import { useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatArea, formatDate, formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { GENDER_LABELS, RESIDENT_STATUS_LABELS, RESIDENT_STATUS_TONES } from '../../residents/types'
import { ApartmentForm } from '../components/ApartmentForm'
import { AssignOwnerDialog } from '../components/AssignOwnerDialog'
import type { ApartmentDetail } from '../types'

export function ApartmentDetailPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const [data, setData] = useState<ApartmentDetail | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [editing, setEditing] = useState(false)
  const [addingOwner, setAddingOwner] = useState(false)
  const [copyingPayer, setCopyingPayer] = useState(false)
  const [copyError, setCopyError] = useState('')
  const [notice, setNotice] = useState('')
  const copyPending = useRef(false)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setNotFound(false)
    setData(null)
    setEditing(false)
    setAddingOwner(false)
    setCopyError('')
    setNotice('')
    if (!id || !/^\d{1,19}$/.test(id)) { setNotFound(true); setLoading(false); return () => controller.abort() }
    api<ApartmentDetail>('/apartments/' + id, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (controller.signal.aborted) return
        if (cause instanceof ApiError && (cause.status === 404 || cause.status === 400)) setNotFound(true)
        else setError(cause instanceof Error ? cause.message : 'Không tải được căn hộ.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])

  async function copyRepresentativeToPayer() {
    if (!data || copyPending.current) return
    copyPending.current = true
    setCopyingPayer(true)
    setCopyError('')
    setNotice('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<ApartmentDetail>(`/apartments/${data.id}/copy-representative-payer`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
      })
      setData(updated)
      setNotice(updated.payerPhone
        ? 'Đã sao chép thông tin người đại diện làm người chịu phí.'
        : 'Đã sao chép họ tên người đại diện làm người chịu phí. Người đại diện chưa có số điện thoại.')
    } catch (cause) {
      setCopyError(cause instanceof Error ? cause.message : 'Không sao chép được thông tin người đại diện.')
    } finally {
      copyPending.current = false
      setCopyingPayer(false)
    }
  }

  return <>
    <Link className="apartment-back-link" to="/apartments">← Danh sách căn hộ</Link>
    {loading ? <PageState kind="loading" title="Đang tải căn hộ…" /> : notFound ? <PageState kind="empty" title="Không tìm thấy căn hộ" description="Căn hộ không tồn tại hoặc đường dẫn chưa đúng." />
      : error ? <PageState kind="error" title="Không tải được căn hộ" description={error} onRetry={() => setAttempt(value => value + 1)} /> : data && <>
      <section className="dashboard-intro apartments-intro">
        <div>
          <p className="eyebrow">THÔNG TIN CĂN HỘ</p>
          <h1>Căn hộ {data.code}</h1>
          <p className="description">Thông tin căn hộ, người chịu trách nhiệm thanh toán và hộ gia đình đang cư trú.</p>
        </div>
        {admin && <Button onClick={() => setEditing(true)}>Sửa căn hộ</Button>}
      </section>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      <div className="dashboard-grid apartment-detail-grid">
        <section className="panel" aria-labelledby="apartment-details-title">
          <div className="panel-heading">
            <h2 id="apartment-details-title">Thông tin chung</h2>
            <div className="apartment-row-actions">
              <Badge tone={data.occupied ? 'success' : 'neutral'}>{data.occupied ? 'Có hộ đang ở' : 'Còn trống'}</Badge>
              <Badge tone={data.status === 'ACTIVE' ? 'success' : 'neutral'}>{data.status === 'ACTIVE' ? 'Đang hoạt động' : 'Ngừng sử dụng'}</Badge>
            </div>
          </div>
          <dl className="account-details">
            <div><dt>Mã căn hộ</dt><dd>{data.code}</dd></div>
            <div><dt>Tầng</dt><dd>{data.floor}</dd></div>
            <div><dt>Diện tích</dt><dd>{formatArea(data.area)}</dd></div>
            <div><dt>Ngày tạo</dt><dd>{formatDateTime(data.createdAt)}</dd></div>
            <div><dt>Cập nhật gần nhất</dt><dd>{formatDateTime(data.updatedAt)}</dd></div>
          </dl>
          {data.status === 'INACTIVE' && <p className="ui-hint">Căn hộ đã ngừng sử dụng. Thông tin vẫn được giữ để tra cứu.</p>}
        </section>

        <section className="panel" aria-labelledby="apartment-payer-title">
          <div className="panel-heading">
            <h2 id="apartment-payer-title">Người chịu phí</h2>
            {admin && data.household?.representative && (
              <Button variant="secondary" busy={copyingPayer} busyLabel="Đang sao chép…" onClick={() => void copyRepresentativeToPayer()}>
                Dùng người đại diện
              </Button>
            )}
          </div>
          <dl className="account-details">
            <div><dt>Họ và tên</dt><dd>{data.payerName || 'Chưa cập nhật'}</dd></div>
            <div><dt>Số điện thoại</dt><dd>{data.payerPhone || 'Chưa cập nhật'}</dd></div>
            <div><dt>Địa chỉ liên hệ</dt><dd>{data.payerAddress || 'Chưa cập nhật'}</dd></div>
          </dl>
          {copyError && <p className="login-error" role="alert">{copyError}</p>}
          <p className="apartment-readiness">
            <Badge tone={data.billingReady ? 'success' : 'warning'}>
              {data.billingReady ? 'Đủ thông tin tính phí' : data.status === 'INACTIVE' ? 'Đã ngừng sử dụng' : 'Thiếu thông tin người chịu phí'}
            </Badge>
          </p>
          {!data.billingReady && data.status === 'ACTIVE' && (
            <p className="ui-hint">Cần bổ sung họ tên và số điện thoại người chịu phí trước khi phát hành hóa đơn.</p>
          )}
        </section>

        <section className="panel apartment-household-panel" aria-labelledby="apartment-owner-title">
          <div className="panel-heading">
            <h2 id="apartment-owner-title">Chủ hộ</h2>
            {admin && !data.owner && data.status === 'ACTIVE' && <Button onClick={() => setAddingOwner(true)}>Thêm chủ hộ</Button>}
          </div>
          {data.owner ? (
            <dl className="account-details">
              <div><dt>Họ và tên</dt><dd>{data.owner.fullName}</dd></div>
              <div><dt>Tài khoản</dt><dd>{data.owner.username}</dd></div>
              <div><dt>Số điện thoại</dt><dd>{data.owner.phone || 'Chưa cập nhật'}</dd></div>
              <div><dt>Trạng thái tài khoản</dt><dd>{data.owner.active ? 'Đang hoạt động' : 'Đã khóa'}</dd></div>
            </dl>
          ) : (
            <p className="description">
              Chưa thêm chủ hộ cho căn hộ này.{admin && ' Tạo tài khoản Chủ hộ ở trang Quản lý tài khoản, sau đó tìm và chọn tại đây.'}
            </p>
          )}
        </section>

        <section className="panel apartment-household-panel" aria-labelledby="apartment-household-title">
          <div className="panel-heading">
            <h2 id="apartment-household-title">Hộ gia đình và cư dân</h2>
            {data.household ? (
              <Link className="apartment-link" to={`/households/${data.household.id}`}>Quản lý hộ {data.household.code} →</Link>
            ) : (
              admin && data.status === 'ACTIVE' && (
                <Link className="status-page-link" style={{ marginTop: 0 }} to={`/households?createForApartmentId=${data.id}`}>
                  Lập hộ gia đình tại căn này
                </Link>
              )
            )}
          </div>
          {data.household ? (
            <>
              <dl className="account-details" style={{ marginBottom: 24 }}>
                <div><dt>Mã hộ gia đình</dt><dd><Link className="apartment-link" to={`/households/${data.household.id}`}>{data.household.code}</Link></dd></div>
                <div><dt>Người đại diện</dt><dd>{data.household.representative ? `${data.household.representative.fullName}${data.household.representative.phone ? ` (${data.household.representative.phone})` : ''}` : 'Chưa có'}</dd></div>
                <div><dt>Số thành viên hiện tại</dt><dd>{data.household.memberCount}</dd></div>
                <div><dt>Ngày chuyển vào</dt><dd>{formatDate(data.household.moveInDate)}</dd></div>
              </dl>
              <Table caption={`Thành viên đang cư trú tại căn hộ ${data.code}`} rows={data.household.members} rowKey={member => member.id}
                columns={[
                  { key: 'fullName', title: 'Họ và tên', render: m => <><strong>{m.fullName}</strong>{m.representative && <span className="user-own-label">Đại diện</span>}</> },
                  { key: 'dateOfBirth', title: 'Ngày sinh', render: m => formatDate(m.dateOfBirth) },
                  { key: 'gender', title: 'Giới tính', render: m => m.gender ? GENDER_LABELS[m.gender] : '—' },
                  { key: 'relationship', title: 'Quan hệ', render: m => m.relationship },
                  { key: 'phone', title: 'SĐT', render: m => m.phone || 'Chưa có' },
                  { key: 'status', title: 'Trạng thái', render: m => <Badge tone={RESIDENT_STATUS_TONES[m.status]}>{RESIDENT_STATUS_LABELS[m.status]}</Badge> },
                ]} />
            </>
          ) : (
            <p className="description">Căn hộ hiện đang trống — chưa có hộ gia đình đang cư trú.</p>
          )}
        </section>
      </div>
      {editing && <ApartmentForm apartment={data} onClose={() => setEditing(false)} onSaved={() => { setEditing(false); setNotice('Đã cập nhật căn hộ.'); setAttempt(v => v + 1) }} />}
      {addingOwner && <AssignOwnerDialog apartment={data} onClose={() => setAddingOwner(false)} onSaved={() => { setAddingOwner(false); setNotice('Đã thêm chủ hộ.'); setAttempt(v => v + 1) }} />}
    </>}
  </>
}
