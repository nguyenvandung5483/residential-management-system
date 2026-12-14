import { useEffect, useId, useRef, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { ListPageLayout, RowActions } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { PageState } from '../../../components/ui/PageState'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ResidenceEventsSection } from '../../households/components/ResidenceEventsSection'
import { ResidentFormModal } from '../components/ResidentFormModal'
import { householdReturnTo } from '../../households/householdNavigation'
import { ResidentMoveOutModal } from '../components/ResidentMoveOutModal'
import { GENDER_LABELS, RESIDENCE_STATUS_LABELS, RESIDENCE_STATUS_TONES } from '../types'
import type { Resident } from '../types'
import '../residents.css'

const tabs = ['Thông tin cá nhân', 'Đăng ký cư trú', 'Lịch sử biến động'] as const

export function ResidentDetailPage() {
  const { id } = useParams()
  const [params] = useSearchParams()
  const backUrl = householdReturnTo(params.get('returnTo')) || `/residents${params.size ? `?${params}` : ''}`
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const [data, setData] = useState<Resident | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [tab, setTab] = useState(0)
  const [editing, setEditing] = useState(false)
  const [movingOut, setMovingOut] = useState(false)
  const [notice, setNotice] = useState('')
  const [eventReloadKey, setEventReloadKey] = useState(0)
  const tabId = useId()
  const tabButtons = useRef<(HTMLButtonElement | null)[]>([])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setNotFound(false); setData(null)
    setTab(0); setEditing(false); setMovingOut(false); setNotice('')
    if (!id || !/^\d{1,19}$/.test(id)) { setNotFound(true); setLoading(false); return () => controller.abort() }
    api<Resident>(`/residents/${id}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (controller.signal.aborted) return
        if (cause instanceof ApiError && (cause.status === 404 || cause.status === 400)) setNotFound(true)
        else setError(cause instanceof Error ? cause.message : 'Không tải được nhân khẩu.')
      }).finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])

  function saved(resident: Resident) {
    setData(resident); setEditing(false); setMovingOut(false)
    setNotice('Đã cập nhật hồ sơ nhân khẩu.')
    setEventReloadKey(v => v + 1)
  }

  return <ListPageLayout className="resident-detail-page">
    <nav className="resident-breadcrumb" aria-label="Đường dẫn"><Link to="/dashboard"><AppIcon name="house" /><span className="ui-visually-hidden">Tổng quan</span></Link><span>/</span><Link to={backUrl}>Nhân khẩu</Link><span>/</span><span aria-current="page">Chi tiết nhân khẩu</span></nav>
    <PageHeader title="Chi tiết nhân khẩu" actions={<Link className="apartment-back-link" to={backUrl}><AppIcon name="back" />Quay lại</Link>} />
    {loading ? <PageState kind="loading" title="Đang tải nhân khẩu…" />
      : notFound ? <PageState kind="empty" title="Không tìm thấy nhân khẩu" description="Hồ sơ không tồn tại hoặc bạn không có quyền truy cập." />
      : error ? <PageState kind="error" title="Không tải được nhân khẩu" description={error} onRetry={() => setAttempt(v => v + 1)} />
      : data && <>
        <section className="panel resident-summary" aria-label="Thông tin nhân khẩu">
          <span className="resident-avatar resident-avatar--large" aria-hidden="true">{data.fullName.trim().split(/\s+/).at(-1)?.charAt(0).toLocaleUpperCase('vi')}</span>
          <div className="resident-summary-name"><h2>{data.fullName}</h2><div className="resident-summary-meta"><span>{data.relationship === 'HEAD' ? 'Chủ hộ' : data.relationship}</span><span>Căn hộ {data.apartmentCode || '—'}</span><Badge tone={RESIDENCE_STATUS_TONES[data.residenceStatus]}>{RESIDENCE_STATUS_LABELS[data.residenceStatus]}</Badge></div></div>
          {canManage && <RowActions>
            <ActionButton action="edit" blockedReason={!data.active ? 'Không thể chỉnh sửa nhân khẩu đã ngừng cư trú.' : undefined} onClick={() => setEditing(true)}>Chỉnh sửa</ActionButton>
            <ActionButton action="moveOut" blockedReason={!data.active ? 'Nhân khẩu đã ngừng cư trú.' : data.representative || data.relationship === 'HEAD' ? 'Cần đổi chủ hộ hoặc xác nhận cả hộ chuyển đi trước khi ghi nhận chủ hộ rời hộ.' : undefined} onClick={() => setMovingOut(true)}>Rời hộ gia đình</ActionButton>
          </RowActions>}
        </section>
        {notice && <p role="status" className="profile-success">{notice}</p>}
        <div role="tablist" aria-label="Chi tiết nhân khẩu" className="resident-tabs">
          {tabs.map((label, index) => <button key={label} ref={node => { tabButtons.current[index] = node }} type="button" role="tab" id={`${tabId}-tab-${index}`} aria-controls={`${tabId}-panel-${index}`} aria-selected={tab === index} tabIndex={tab === index ? 0 : -1}
            onClick={() => setTab(index)} onKeyDown={event => {
              const next = event.key === 'ArrowRight' ? (index + 1) % tabs.length : event.key === 'ArrowLeft' ? (index + tabs.length - 1) % tabs.length : event.key === 'Home' ? 0 : event.key === 'End' ? tabs.length - 1 : null
              if (next !== null) { event.preventDefault(); setTab(next); tabButtons.current[next]?.focus() }
            }}>{label}</button>)}
        </div>
        {tabs.map((_, index) => <div key={index} role="tabpanel" id={`${tabId}-panel-${index}`} aria-labelledby={`${tabId}-tab-${index}`} hidden={tab !== index} tabIndex={0}>
          {tab === index && (index === 0 ? <section className="panel"><h2>Thông tin cá nhân</h2><dl className="resident-info-grid">
            <div><dt>Họ và tên</dt><dd>{data.fullName}</dd></div>
            <div><dt>Ngày sinh</dt><dd>{formatDate(data.birthDate)}</dd></div>
            <div><dt>Giới tính</dt><dd>{GENDER_LABELS[data.gender] || '—'}</dd></div>
            <div><dt>CCCD / Số định danh</dt><dd>{data.identityNumber || 'Chưa cập nhật'}</dd></div>
            <div><dt>Số điện thoại</dt><dd>{data.phone || 'Chưa cập nhật'}</dd></div>
            <div><dt>Quan hệ với chủ hộ</dt><dd>{data.relationship === 'HEAD' ? 'Chủ hộ' : data.relationship}</dd></div>
            <div><dt>Căn hộ</dt><dd>{data.apartmentId ? <Link to={`/apartments/${data.apartmentId}`}>{data.apartmentCode}</Link> : '—'}</dd></div>
            <div><dt>Hộ gia đình</dt><dd>{data.householdId ? <Link to={`/households/${data.householdId}`}>Xem chi tiết hộ gia đình</Link> : '—'}</dd></div>
            <div><dt>Ngày hộ chuyển vào</dt><dd>{formatDate(data.householdMoveInDate)}</dd></div>
            <div><dt>Ngày hộ chuyển đi</dt><dd>{formatDate(data.householdMoveOutDate)}</dd></div>
            <div className="resident-info-note"><dt>Ghi chú</dt><dd>{data.note || '—'}</dd></div>
          </dl></section>
            : index === 1 ? <section className="panel"><h2>Đăng ký cư trú</h2><Link to={`/residence-registrations?q=${encodeURIComponent(data.identityNumber || data.fullName)}`}>Xem và quản lý đăng ký cư trú</Link></section>
              : <ResidenceEventsSection title="Lịch sử biến động" endpoint={`/residents/${data.id}/events`} showResident={false} showApartment reloadKey={eventReloadKey} />)}
        </div>)}
        {editing && <ResidentFormModal resident={data} onClose={() => setEditing(false)} onSaved={saved} />}
        {movingOut && <ResidentMoveOutModal resident={data} onClose={() => setMovingOut(false)} onSaved={saved} />}
      </>}
  </ListPageLayout>
}
