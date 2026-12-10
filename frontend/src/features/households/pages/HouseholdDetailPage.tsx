import { AppIcon } from '../../../components/ui/AppIcon'
import { ActionButton } from '../../../components/ui/ActionButton'
import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatArea, formatDate, formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { StatCardGroup } from '../../../components/ui/ListPageLayout'
import { StatCard } from '../../../components/ui/StatCard'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ResidentFormModal } from '../../residents/components/ResidentFormModal'
import { ResidentMoveOutModal } from '../../residents/components/ResidentMoveOutModal'
import { GENDER_LABELS } from '../../residents/types'
import type { Resident } from '../../residents/types'
import { HouseholdEditModal } from '../components/HouseholdEditModal'
import { ChangeRepresentativeModal } from '../components/ChangeRepresentativeModal'
import { HouseholdMoveOutModal } from '../components/HouseholdMoveOutModal'
import { ResidenceEventsSection, ResidentEventsModal } from '../components/ResidenceEventsSection'
import { householdTitle } from '../types'
import type { HouseholdDetail } from '../types'
import { HouseholdVehicles } from '../../vehicles/VehiclesPage'

export function HouseholdDetailPage() {
  const { id } = useParams()
  const location = useLocation()
  const { user } = useAuth()
  const canManage = user?.role === 'ADMIN' || user?.role === 'STAFF'

  const [data, setData] = useState<HouseholdDetail | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [eventReloadKey, setEventReloadKey] = useState(0)
  const [notice, setNotice] = useState('')
  const [editingHousehold, setEditingHousehold] = useState(false)
  const [changingRep, setChangingRep] = useState(false)
  const [movingOutHousehold, setMovingOutHousehold] = useState(false)
  const [residentEditor, setResidentEditor] = useState<{ resident: Resident | null } | null>(null)
  const [movingOutResident, setMovingOutResident] = useState<Resident | null>(null)
  const [eventsResident, setEventsResident] = useState<Resident | null>(null)

  useEffect(() => {
    const initialNotice = (location.state as { notice?: string } | null)?.notice
    if (initialNotice) setNotice(initialNotice)
  }, [location.state])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setNotFound(false)
    setData(null)
    if (!id || !/^\d{1,19}$/.test(id)) {
      setNotFound(true)
      setLoading(false)
      return () => controller.abort()
    }
    api<HouseholdDetail>(`/households/${id}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => {
        if (controller.signal.aborted) return
        if (cause instanceof ApiError && (cause.status === 404 || cause.status === 400)) setNotFound(true)
        else setError(cause instanceof Error ? cause.message : 'Không tải được hộ gia đình.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt])

  const activeMembers = data ? data.members.filter(member => member.active) : []
  const inactiveCount = data ? data.members.length - activeMembers.length : 0

  return <>
    <nav className="apartment-breadcrumb" aria-label="Đường dẫn">
      <Link to="/households"><AppIcon name="back" />Danh sách hộ gia đình</Link>
      <span aria-hidden="true">/</span>
      <span aria-current="page">{data ? householdTitle(data) : 'Chi tiết hộ gia đình'}</span>
    </nav>
    {loading ? <PageState kind="loading" title="Đang tải hộ gia đình…" />
      : notFound ? <PageState kind="empty" title="Không tìm thấy hộ gia đình" description="Hộ gia đình không tồn tại hoặc bạn không có quyền truy cập." />
      : error ? <PageState kind="error" title="Không tải được hộ gia đình" description={error} onRetry={() => setAttempt(v => v + 1)} />
      : data && <>
        <section className="dashboard-intro apartments-intro">
          <div>
            <h2>{householdTitle(data)}</h2>
            <p className="description">
              Căn hộ <Link className="apartment-link" to={`/apartments/${data.apartment.id}`}>{data.apartment.code}</Link> · Tầng {data.apartment.floor} ({formatArea(data.apartment.area)})
            </p>
            <p><Link className="apartment-link" to={`/receipts?receiptType=DONATION&householdId=${encodeURIComponent(data.id)}`}>Lịch sử đóng góp của hộ</Link></p>
          </div>
          {canManage && data.active && (
            <div className="apartment-row-actions">
              <ActionButton action="edit" variant="secondary" onClick={() => { setNotice(''); setEditingHousehold(true) }}>Sửa thông tin hộ</ActionButton>
              <ActionButton action="role" variant="secondary"
                blockedReason={activeMembers.length < 2 ? 'Cần ít nhất 2 thành viên đang cư trú để đổi chủ hộ' : undefined}
                onClick={() => { setNotice(''); setChangingRep(true) }}>
                Đổi chủ hộ
              </ActionButton>
              <Button onClick={() => { setNotice(''); setResidentEditor({ resident: null }) }}><AppIcon name="addMember" />Thêm thành viên</Button>
              <ActionButton action="moveOut" variant="danger" onClick={() => { setNotice(''); setMovingOutHousehold(true) }}>Xác nhận cả hộ chuyển đi</ActionButton>
            </div>
          )}
        </section>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
          <StatCardGroup label="Thông tin tổng quan hộ gia đình">
          <StatCard
            label="Trạng thái cư trú"
            icon={<AppIcon name="house" />}
            tone={data.active ? 'success' : 'neutral'}
            value={data.active ? 'Đang cư trú' : 'Đã chuyển đi'}
          />
          <StatCard
            label="Chủ hộ"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={data.representative?.fullName || 'Chưa cập nhật'}
          />
          <StatCard
            label="Thành viên đang cư trú"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={`${activeMembers.length} người`}
          />
            <StatCard
              label="Ngày chuyển vào"
              icon={<AppIcon name="history" />}
              tone="neutral"
              value={formatDate(data.moveInDate)}
            />
          </StatCardGroup>
        </div>

        {notice && <p className="profile-success" role="status">{notice}</p>}
        {canManage && <HouseholdVehicles householdId={data.id} active={data.active} />}

        <div className="dashboard-grid apartment-detail-grid">
          <section className="panel" aria-labelledby="household-details-title">
            <div className="panel-heading">
              <h2 id="household-details-title">Thông tin cư trú</h2>
              <Badge tone={data.active ? 'success' : 'neutral'}>{data.active ? 'Đang cư trú' : 'Đã chuyển đi'}</Badge>
            </div>
            <dl className="account-details">
              <div>
                <dt>Căn hộ</dt>
                <dd><Link className="apartment-link" to={`/apartments/${data.apartment.id}`}>{data.apartment.code} (Tầng {data.apartment.floor})</Link></dd>
              </div>
              <div><dt>Số nhân khẩu hiện tại</dt><dd>{data.active ? activeMembers.length : 0}</dd></div>
              <div><dt>Ngày chuyển đến</dt><dd>{formatDate(data.moveInDate)}</dd></div>
              <div><dt>Ngày chuyển đi</dt><dd>{data.moveOutDate ? formatDate(data.moveOutDate) : 'Chưa chuyển đi (đang cư trú)'}</dd></div>
              <div><dt>Ghi chú</dt><dd>{data.note || 'Không có'}</dd></div>
              <div><dt>Ngày tạo hồ sơ</dt><dd>{formatDateTime(data.createdAt)}</dd></div>
            </dl>
          </section>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
          <StatCardGroup label="Thông tin tổng quan hộ gia đình">
          <StatCard
            label="Trạng thái cư trú"
            icon={<AppIcon name="house" />}
            tone={data.active ? 'success' : 'neutral'}
            value={data.active ? 'Đang cư trú' : 'Đã chuyển đi'}
          />
          <StatCard
            label="Chủ hộ"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={data.representative?.fullName || 'Chưa cập nhật'}
          />
          <StatCard
            label="Thành viên đang cư trú"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={`${activeMembers.length} người`}
          />
            <StatCard
              label="Ngày chuyển vào"
              icon={<AppIcon name="history" />}
              tone="neutral"
              value={formatDate(data.moveInDate)}
            />
          </StatCardGroup>
        </div>

          <section className="panel" aria-labelledby="household-rep-title">
            <div className="panel-heading">
              <h2 id="household-rep-title">Chủ hộ &amp; Tài khoản cư dân</h2>
              <Badge>{data.active ? 'Chủ hộ hiện tại' : 'Chủ hộ cuối cùng'}</Badge>
            </div>
            <dl className="account-details">
              <div><dt>Chủ hộ</dt><dd>{data.representative?.fullName || 'Chưa ghi nhận'}</dd></div>
              <div><dt>Số điện thoại</dt><dd>{data.representative?.phone || 'Chưa cập nhật'}</dd></div>
              <div><dt>Số CCCD / Định danh</dt><dd>{data.representative?.identityNumber || 'Chưa cập nhật'}</dd></div>
              <div><dt>Tên đăng nhập</dt><dd>{data.account?.username || 'Chưa liên kết'}</dd></div>
              <div><dt>Email tài khoản</dt><dd>{data.account?.email || 'Chưa cập nhật'}</dd></div>
              <div>
                <dt>Trạng thái tài khoản</dt>
                <dd>
                  {data.account
                    ? <Badge tone={data.account.active ? 'success' : 'neutral'}>{data.account.active ? 'Đang hoạt động' : 'Đã khóa'}</Badge>
                    : '—'}
                </dd>
              </div>
            </dl>
          </section>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
          <StatCardGroup label="Thông tin tổng quan hộ gia đình">
          <StatCard
            label="Trạng thái cư trú"
            icon={<AppIcon name="house" />}
            tone={data.active ? 'success' : 'neutral'}
            value={data.active ? 'Đang cư trú' : 'Đã chuyển đi'}
          />
          <StatCard
            label="Chủ hộ"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={data.representative?.fullName || 'Chưa cập nhật'}
          />
          <StatCard
            label="Thành viên đang cư trú"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={`${activeMembers.length} người`}
          />
            <StatCard
              label="Ngày chuyển vào"
              icon={<AppIcon name="history" />}
              tone="neutral"
              value={formatDate(data.moveInDate)}
            />
          </StatCardGroup>
        </div>

          <section className="panel apartment-household-panel" aria-labelledby="household-members-title">
            <div className="panel-heading">
              <div>
                <h2 id="household-members-title">
                  Thành viên hộ gia đình ({activeMembers.length} đang cư trú{inactiveCount > 0 ? `, ${inactiveCount} đã rời hộ` : ''})
                </h2>
                {canManage && data.active && (
                  <p className="ui-hint">
                    Nhân khẩu Chủ hộ không thể ghi nhận rời hộ riêng lẻ; hãy dùng <strong>Đổi chủ hộ</strong> hoặc <strong>Xác nhận cả hộ chuyển đi</strong>.
                  </p>
                )}
              </div>
              {canManage && data.active && (
                <Button variant="secondary" onClick={() => { setNotice(''); setResidentEditor({ resident: null }) }}><AppIcon name="addMember" />Thêm thành viên</Button>
              )}
            </div>
            <Table caption="Danh sách nhân khẩu thuộc hộ gia đình" rows={data.members} rowKey={member => member.id}
              columns={[
                {
                  key: 'fullName',
                  title: 'Họ và tên',
                  render: member => <><strong>{member.fullName}</strong>{member.representative && <span className="user-own-label">Chủ hộ</span>}</>,
                },
                { key: 'birthDate', title: 'Ngày sinh', render: member => formatDate(member.birthDate) },
                { key: 'gender', title: 'Giới tính', render: member => member.gender ? GENDER_LABELS[member.gender] : '—' },
                { key: 'relationship', title: 'Quan hệ', render: member => member.relationship === 'HEAD' ? 'Chủ hộ' : member.relationship },
                {
                  key: 'contact',
                  title: 'SĐT / CCCD',
                  render: member => (
                    <>
                      <div>{member.phone || 'Chưa có SĐT'}</div>
                      <div className="muted">{member.identityNumber || 'Chưa có CCCD'}</div>
                    </>
                  ),
                },
                {
                  key: 'active',
                  title: 'Trạng thái',
                  render: member => <Badge tone={member.active ? 'success' : 'neutral'}>{member.active ? 'Đang cư trú' : 'Đã rời hộ'}</Badge>,
                },
                {
                  key: 'actions',
                  title: 'Thao tác',
                  render: (member: Resident) => {
                    const isHead = member.representative || member.relationship === 'HEAD'
                    return (
                      <div className="apartment-row-actions">
                        <ActionButton action="history" variant="secondary" aria-label={`Lịch sử của ${member.fullName}`}
                          onClick={() => setEventsResident(member)}>Lịch sử</ActionButton>
                        {canManage && data.active && member.active && (
                          <>
                            <ActionButton action="edit" variant="secondary" aria-label={`Sửa thông tin ${member.fullName}`}
                              onClick={() => { setNotice(''); setResidentEditor({ resident: member }) }}>Sửa</ActionButton>
                            <ActionButton action="moveOut" variant="danger"
                              blockedReason={isHead ? 'Dùng Đổi chủ hộ hoặc Xác nhận cả hộ chuyển đi đối với Chủ hộ' : undefined}
                              aria-label={`Ghi nhận rời hộ ${member.fullName}`}
                              onClick={() => { setNotice(''); setMovingOutResident(member) }}>
                              Rời hộ
                            </ActionButton>
                          </>
                        )}
                      </div>
                    )
                  },
                },
              ]} />
          </section>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
          <StatCardGroup label="Thông tin tổng quan hộ gia đình">
          <StatCard
            label="Trạng thái cư trú"
            icon={<AppIcon name="house" />}
            tone={data.active ? 'success' : 'neutral'}
            value={data.active ? 'Đang cư trú' : 'Đã chuyển đi'}
          />
          <StatCard
            label="Chủ hộ"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={data.representative?.fullName || 'Chưa cập nhật'}
          />
          <StatCard
            label="Thành viên đang cư trú"
            icon={<AppIcon name="people" />}
            tone="primary"
            value={`${activeMembers.length} người`}
          />
            <StatCard
              label="Ngày chuyển vào"
              icon={<AppIcon name="history" />}
              tone="neutral"
              value={formatDate(data.moveInDate)}
            />
          </StatCardGroup>
        </div>

          <details className="apartment-household-panel" open>
            <summary style={{ cursor: 'pointer', padding: '16px 20px', display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '12px', listStyle: 'none' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                <span style={{ width: '40px', height: '40px', borderRadius: '12px', backgroundColor: '#eff6ff', color: '#2563eb', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                  <AppIcon name="house" />
                </span>
                <div>
                  <div style={{ fontWeight: 700, fontSize: '15px', color: '#0f172a' }}>Hồ sơ thường trú / tạm trú / tạm vắng của hộ</div>
                  <div style={{ fontSize: '13px', color: '#64748b', marginTop: '2px' }}>Quản lý các giấy tờ và lịch sử biến động cư trú liên quan đến hộ gia đình.</div>
                </div>
              </div>
              <span className="btn btn-secondary" style={{ fontSize: '13px', padding: '6px 12px', flexShrink: 0 }}>Mở rộng / Thu gọn</span>
            </summary>
            <div style={{ padding: '0 20px 16px' }}>
              <ResidenceEventsSection
                title="Lịch sử biến động cư trú của hộ"
                endpoint={`/households/${data.id}/events`}
                reloadKey={eventReloadKey}
                showResident
              />
            </div>
          </details>

          <section className="apartment-household-panel" style={{ padding: '16px 20px', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
              <span style={{ width: '40px', height: '40px', borderRadius: '12px', backgroundColor: '#eff6ff', color: '#2563eb', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                <AppIcon name="history" />
              </span>
              <div>
                <h3 style={{ margin: 0, fontSize: '15px', fontWeight: 700, color: '#0f172a' }}>Yêu cầu đang chờ duyệt</h3>
                <p className="ui-hint" style={{ margin: '2px 0 0' }}>
                  Danh sách các yêu cầu thay đổi nhân khẩu, tạm trú/tạm vắng đang trong quá trình xử lý.
                </p>
              </div>
            </div>
            <Link className="btn btn-secondary" to={canManage ? '/residence-requests' : '/my-requests'}>
              Xem tất cả →
            </Link>
          </section>
        </div>

        {editingHousehold && (
          <HouseholdEditModal household={data} onClose={() => setEditingHousehold(false)}
            onSaved={updated => {
              setData(updated)
              setEditingHousehold(false)
              setEventReloadKey(k => k + 1)
              setNotice('Đã cập nhật thông tin hộ gia đình.')
            }} />
        )}
        {changingRep && (
          <ChangeRepresentativeModal household={data} onClose={() => setChangingRep(false)}
            onSaved={updated => {
              setData(updated)
              setChangingRep(false)
              setEventReloadKey(k => k + 1)
              setNotice(`Đã đổi chủ hộ sang ${updated.representative?.fullName}. Tài khoản chủ hộ cũ đã được thu hồi.`)
            }} />
        )}
        {movingOutHousehold && (
          <HouseholdMoveOutModal household={data} onClose={() => setMovingOutHousehold(false)}
            onSaved={updated => {
              setData(updated)
              setMovingOutHousehold(false)
              setEventReloadKey(k => k + 1)
              setNotice(`Đã xác nhận hộ chuyển đi khỏi căn ${updated.apartment.code}. Tài khoản cư dân đã khóa và căn hộ đã trống.`)
            }} />
        )}
        {residentEditor && (
          <ResidentFormModal resident={residentEditor.resident}
            fixedHousehold={{ id: data.id, label: householdTitle(data), apartmentCode: data.apartment.code }}
            onClose={() => setResidentEditor(null)}
            onSaved={saved => {
              setResidentEditor(null)
              setNotice(residentEditor.resident ? `Đã cập nhật nhân khẩu ${saved.fullName}.` : `Đã thêm thành viên ${saved.fullName}.`)
              setAttempt(v => v + 1)
              setEventReloadKey(k => k + 1)
            }} />
        )}
        {movingOutResident && (
          <ResidentMoveOutModal resident={movingOutResident} onClose={() => setMovingOutResident(null)}
            onSaved={saved => {
              setMovingOutResident(null)
              setNotice(`Đã ghi nhận nhân khẩu ${saved.fullName} rời hộ / ngừng cư trú.`)
              setAttempt(v => v + 1)
              setEventReloadKey(k => k + 1)
            }} />
        )}
        {eventsResident && (
          <ResidentEventsModal
            residentId={eventsResident.id}
            residentName={eventsResident.fullName}
            onClose={() => setEventsResident(null)}
          />
        )}
      </>}
  </>
}
