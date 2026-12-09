import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { RowActions } from '../../../components/ui/ListPageLayout'
import { StatCardGroup } from '../../../components/ui/ListPageLayout'
import { StatCard } from '../../../components/ui/StatCard'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { Tooltip } from '../../../components/ui/Tooltip'
import { api, ApiError } from '../../../lib/api'
import { formatDate, formatDateTime } from '../../../lib/format'
import { OwnLifecycleRequestModal } from '../../residents/components/OwnLifecycleRequestModal'
import type { LifecycleRequestModalState } from '../../residents/components/OwnLifecycleRequestModal'
import { OwnMemberModal } from '../../residents/components/OwnMemberModal'
import { OwnRequestDetails } from '../../residents/components/OwnRequestDetails'
import { REQUEST_TYPE_LABELS, REQUEST_TYPE_TONES } from '../../residents/ownRequests'
import type { OwnRequest, OwnRequestsPage } from '../../residents/ownRequests'
import {
  EFFECTIVE_STATE_LABELS,
  EFFECTIVE_STATE_TONES,
  REGISTRATION_TYPE_LABELS,
  REGISTRATION_TYPE_TONES,
} from '../../residents/types'
import type { ResidenceRegistrationPage, Resident } from '../../residents/types'
import type { HouseholdDetail } from '../types'

export function OwnHouseholdPage() {
  const [params, setParams] = useSearchParams()
  const [data, setData] = useState<HouseholdDetail | null>(null)
  const [requests, setRequests] = useState<OwnRequestsPage | null>(null)
  const [registrations, setRegistrations] = useState<ResidenceRegistrationPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [noHousehold, setNoHousehold] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ member: Resident | null; mode: 'add' | 'edit' | 'view' } | null>(null)
  const [lifecycleModal, setLifecycleModal] = useState<LifecycleRequestModalState | null>(null)
  const [request, setRequest] = useState<OwnRequest | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setNoHousehold(false); setData(null); setRequests(null); setRegistrations(null)
    Promise.all([
      api<HouseholdDetail>('/households/me', { signal: controller.signal }),
      api<OwnRequestsPage>('/residence-requests/mine?status=PENDING', { signal: controller.signal }),
      api<ResidenceRegistrationPage>('/residence-registrations?size=50&sort=startDate,desc', { signal: controller.signal }),
    ])
      .then(([household, pending, regs]) => {
        if (!controller.signal.aborted) {
          setData(household)
          setRequests(pending)
          setRegistrations(regs)
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setNoHousehold(cause instanceof ApiError && cause.status === 404)
          setError(cause instanceof Error ? cause.message : 'Không tải được hộ gia đình.')
        }
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    if (!data) return
    const memberId = params.get('editMemberId')
    if (memberId) {
      const member = data.members.find(item => item.id === memberId && item.active)
      if (member) setEditor({ member, mode: 'edit' })
      setParams({}, { replace: true })
    } else if (params.get('action') === 'add-member') {
      setEditor({ member: null, mode: 'add' })
      setParams({}, { replace: true })
    }
  }, [data, params, setParams])

  const eligibleNextHeads = data ? data.members.filter(m => m.active && !m.representative) : []

  return (
    <div className="resident-workspace">
      <nav className="apartment-breadcrumb" aria-label="Đường dẫn">
        <Link to="/dashboard"><AppIcon name="house" />Trang chủ</Link>
        <span aria-hidden="true">/</span>
        <span aria-current="page">Hộ gia đình</span>
      </nav>
      <section className="dashboard-intro apartments-intro">
        <div>
          <h1>Hộ gia đình</h1>
          <p className="description">
            Theo dõi căn hộ đang cư trú, thành viên hộ, hồ sơ thường trú / tạm trú / tạm vắng và gửi yêu cầu tới Ban quản trị.
          </p>
        </div>
        {data && (
          <div className="ui-filter-actions">
            <Button onClick={() => setEditor({ member: null, mode: 'add' })}>
              <AppIcon name="addMember" />Thêm thành viên
            </Button>
            <Button variant="secondary" onClick={() => setLifecycleModal({ kind: 'registration' })}>
              <AppIcon name="registrations" />Đăng ký cư trú / tạm vắng
            </Button>
            <Tooltip
              label="Cần ít nhất một thành viên khác đang cư trú để bàn giao vai trò chủ hộ"
              disabled={eligibleNextHeads.length > 0}
            >
              <Button
                variant="secondary"
                disabled={eligibleNextHeads.length === 0}
                onClick={() => setLifecycleModal({ kind: 'changeRepresentative' })}
              >
                <AppIcon name="role" />Đổi chủ hộ
              </Button>
            </Tooltip>
            <Button variant="secondary" onClick={() => setLifecycleModal({ kind: 'moveOutHousehold' })}>
              <AppIcon name="moveOut" />Cả hộ chuyển đi
            </Button>
          </div>
        )}
      </section>
      {notice && <p className="profile-success" role="status">{notice}</p>}
      {loading ? (
        <PageState kind="loading" title="Đang tải hộ gia đình…" />
      ) : noHousehold ? (
        <PageState
          kind="empty"
          title="Chưa có hộ gia đình đang cư trú"
          description="Tài khoản chưa gắn với hộ gia đình đang cư trú. Liên hệ Ban quản trị nếu cần kiểm tra."
        />
      ) : error ? (
        <PageState kind="error" title="Không tải được hộ gia đình" description={error} onRetry={() => setAttempt(value => value + 1)} />
      ) : data && (
        <>
          <div role="region" aria-label="Thông tin tổng quan hộ gia đình" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '16px' }}>
            <StatCard
              label="Căn hộ hiện tại"
              icon={<AppIcon name="building" />}
              tone="primary"
              value={`Căn hộ ${data.apartment.code}`}
            />
            <StatCard
              label="Chủ hộ"
              icon={<AppIcon name="people" />}
              tone="primary"
              value={data.representative?.fullName || 'Chưa ghi nhận'}
            />
            <StatCard
              label="Ngày chuyển vào"
              icon={<AppIcon name="history" />}
              tone="neutral"
              value={formatDate(data.moveInDate)}
            />
            <StatCard
              label="Số nhân khẩu đang ở"
              icon={<AppIcon name="people" />}
              tone="success"
              value={`${data.memberCount} người`}
            />
            <StatCard
              label="Yêu cầu chờ duyệt"
              icon={<AppIcon name="requests" />}
              tone={requests?.statistics.PENDING ? 'warning' : 'neutral'}
              value={`${requests?.statistics.PENDING ?? 0} yêu cầu`}
            />
          </div>

          <section className="panel">
            <h2 className="apartment-section-heading"><AppIcon name="people" />Danh sách thành viên</h2>
            <Table
              caption="Thành viên của hộ gia đình"
              rows={data.members}
              rowKey={member => member.id}
              columns={[
                {
                  key: 'name',
                  title: 'Thành viên',
                  render: member => (
                    <div className="resident-member-name">
                      <span className="account-avatar" aria-hidden="true">{member.fullName.charAt(0)}</span>
                      <strong>{member.fullName}</strong>
                    </div>
                  ),
                },
                { key: 'birthDate', title: 'Ngày sinh', render: member => formatDate(member.birthDate) },
                {
                  key: 'relationship',
                  title: 'Quan hệ',
                  render: member => member.relationship === 'HEAD' ? <Badge>Chủ hộ</Badge> : member.relationship,
                },
                { key: 'phone', title: 'Số điện thoại', render: member => member.phone || '—' },
                {
                  key: 'active',
                  title: 'Tình trạng',
                  render: member => (
                    <Badge tone={member.active ? 'success' : 'neutral'}>
                      {member.active ? 'Đang cư trú' : 'Đã rời hộ'}
                    </Badge>
                  ),
                },
                {
                  key: 'actions',
                  title: 'Thao tác',
                  render: member => (
                    <RowActions>
                      <ActionButton action="view" variant="secondary" aria-label={`Chi tiết ${member.fullName}`} onClick={() => setEditor({ member, mode: 'view' })}>
                        Chi tiết
                      </ActionButton>
                      {member.active && (
                        <>
                          <ActionButton action="edit" variant="secondary" aria-label={`Chỉnh sửa ${member.fullName}`} onClick={() => setEditor({ member, mode: 'edit' })}>
                            Chỉnh sửa
                          </ActionButton>
                          <ActionButton
                            action="moveOut"
                            variant="secondary"
                            disabled={member.representative}
                            title={member.representative ? 'Chủ hộ dùng nghiệp vụ Đổi chủ hộ hoặc Cả hộ chuyển đi' : 'Báo thành viên rời hộ'}
                            aria-label={`Báo rời hộ ${member.fullName}`}
                            onClick={() => setLifecycleModal({ kind: 'removeMember', member })}
                          >
                            Báo rời hộ
                          </ActionButton>
                        </>
                      )}
                    </RowActions>
                  ),
                },
              ]}
            />
            <p className="ui-hint">
              Thông tin chính thức chỉ thay đổi khi được Ban quản trị phê duyệt (trừ số điện thoại cập nhật trực tiếp cho thành viên đang cư trú).
            </p>
          </section>

          <details className="panel" open>
            <summary style={{ cursor: 'pointer', display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '12px', listStyle: 'none' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                <span style={{ width: '40px', height: '40px', borderRadius: '12px', backgroundColor: '#eff6ff', color: '#2563eb', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                  <AppIcon name="registrations" />
                </span>
                <div>
                  <h2 className="apartment-section-heading" style={{ margin: 0 }}>Hồ sơ thường trú / tạm trú / tạm vắng của hộ</h2>
                  <p className="ui-hint" style={{ margin: '2px 0 0' }}>Quản lý các giấy tờ cư trú liên quan đến hộ gia đình.</p>
                </div>
              </div>
              <span className="btn btn-secondary" style={{ fontSize: '13px', padding: '6px 12px', flexShrink: 0 }}>Mở rộng / Thu gọn</span>
            </summary>
            <div style={{ marginTop: '16px' }}>
            {registrations?.items.length ? (
              <Table
                caption="Đăng ký cư trú của hộ gia đình"
                rows={registrations.items}
                rowKey={reg => reg.id}
                columns={[
                  { key: 'resident', title: 'Nhân khẩu', render: reg => <strong>{reg.residentName}</strong> },
                  {
                    key: 'type',
                    title: 'Loại đăng ký',
                    render: reg => (
                      <Badge tone={REGISTRATION_TYPE_TONES[reg.registrationType]}>
                        {REGISTRATION_TYPE_LABELS[reg.registrationType]}
                      </Badge>
                    ),
                  },
                  {
                    key: 'period',
                    title: 'Thời hạn',
                    render: reg => `${formatDate(reg.startDate)} → ${reg.endDate ? formatDate(reg.endDate) : 'Không thời hạn'}`,
                  },
                  { key: 'address', title: 'Địa chỉ / Nơi đến', render: reg => reg.addressOrDestination || '—' },
                  {
                    key: 'state',
                    title: 'Hiệu lực',
                    render: reg => (
                      <Badge tone={EFFECTIVE_STATE_TONES[reg.effectiveState]}>
                        {EFFECTIVE_STATE_LABELS[reg.effectiveState]}
                      </Badge>
                    ),
                  },
                ]}
              />
            ) : (
              <p className="description">Hộ gia đình chưa có hồ sơ đăng ký thường trú, tạm trú hoặc tạm vắng nào.</p>
            )}
            </div>
          </details>

          <section className="panel">
            <div className="panel-heading">
              <div style={{ display: 'flex', alignItems: 'center', gap: '14px' }}>
                <span style={{ width: '40px', height: '40px', borderRadius: '12px', backgroundColor: '#eff6ff', color: '#2563eb', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                  <AppIcon name="history" />
                </span>
                <div>
                  <h2 className="apartment-section-heading" style={{ margin: 0 }}>Yêu cầu đang chờ duyệt</h2>
                  <p className="ui-hint" style={{ margin: '2px 0 0' }}>Danh sách các yêu cầu đang trong quá trình xử lý.</p>
                </div>
              </div>
              <Link className="apartment-link" to="/my-requests?status=PENDING">
                Xem tất cả <AppIcon name="next" />
              </Link>
            </div>
            {requests?.items.length ? (
              <Table
                caption="Các yêu cầu đang chờ Ban quản trị duyệt"
                rows={requests.items}
                rowKey={item => item.id}
                columns={[
                  {
                    key: 'type',
                    title: 'Loại yêu cầu',
                    render: item => (
                      <Badge tone={REQUEST_TYPE_TONES[item.requestType] || 'neutral'}>
                        {REQUEST_TYPE_LABELS[item.requestType] || item.requestType}
                      </Badge>
                    ),
                  },
                  { key: 'name', title: 'Đối tượng', render: item => <strong>{item.residentName || 'Toàn hộ gia đình'}</strong> },
                  { key: 'created', title: 'Ngày gửi', render: item => formatDateTime(item.createdAt) },
                  { key: 'status', title: 'Trạng thái', render: () => <Badge tone="warning">Chờ duyệt</Badge> },
                  {
                    key: 'detail',
                    title: 'Thao tác',
                    render: item => (
                      <ActionButton action="view" variant="secondary" onClick={() => setRequest(item)}>
                        Chi tiết
                      </ActionButton>
                    ),
                  },
                ]}
              />
            ) : (
              <p className="description">Không có yêu cầu nào đang chờ duyệt.</p>
            )}
            {(requests?.totalElements || 0) > 20 && (
              <Link className="apartment-link" to="/my-requests?status=PENDING">
                Xem tất cả yêu cầu chờ duyệt <AppIcon name="next" />
              </Link>
            )}
          </section>

          {editor && (
            <OwnMemberModal
              key={`${editor.mode}-${editor.member?.id || 'new'}`}
              household={data}
              member={editor.member}
              mode={editor.mode}
              onClose={() => setEditor(null)}
              onSaved={message => {
                setEditor(null)
                setNotice(message)
                setAttempt(value => value + 1)
              }}
            />
          )}

          {lifecycleModal && (
            <OwnLifecycleRequestModal
              household={data}
              state={lifecycleModal}
              onClose={() => setLifecycleModal(null)}
              onSaved={message => {
                setLifecycleModal(null)
                setNotice(message)
                setAttempt(value => value + 1)
              }}
            />
          )}
        </>
      )}
      {request && <OwnRequestDetails request={request} onClose={() => setRequest(null)} />}
    </div>
  )
}
