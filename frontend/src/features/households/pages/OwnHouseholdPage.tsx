import { Info } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { ActionButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { RowActions } from '../../../components/ui/ListPageLayout'
import { StatCard } from '../../../components/ui/StatCard'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { Tooltip } from '../../../components/ui/Tooltip'
import { api, ApiError } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { OwnLifecycleRequestModal } from '../../residents/components/OwnLifecycleRequestModal'
import type { LifecycleRequestModalState } from '../../residents/components/OwnLifecycleRequestModal'
import { OwnMemberModal } from '../../residents/components/OwnMemberModal'
import { REGISTRATION_TYPE_TONES } from '../../residents/types'
import type { ResidenceRegistrationPage, Resident } from '../../residents/types'
import type { HouseholdDetail } from '../types'
import { memberRegistrationTypes, RESIDENT_REQUESTS_UPDATED } from '../ownHousehold'
import '../own-household.css'

async function loadOwnRegistrations(signal: AbortSignal): Promise<ResidenceRegistrationPage> {
  const first = await api<ResidenceRegistrationPage>('/residence-registrations?size=100&page=0&sort=startDate,desc', { signal })
  const items = [...first.items]
  for (let page = 1; page < first.totalPages; page++) {
    const result = await api<ResidenceRegistrationPage>(`/residence-registrations?size=100&page=${page}&sort=startDate,desc`, { signal })
    items.push(...result.items)
  }
  return { ...first, items }
}

export function OwnHouseholdPage() {
  const [params, setParams] = useSearchParams()
  const [data, setData] = useState<HouseholdDetail | null>(null)
  const [registrations, setRegistrations] = useState<ResidenceRegistrationPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [noHousehold, setNoHousehold] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ member: Resident | null; mode: 'add' | 'edit' | 'view' } | null>(null)
  const [lifecycleModal, setLifecycleModal] = useState<LifecycleRequestModalState | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setNoHousehold(false); setData(null); setRegistrations(null)
    Promise.all([
      api<HouseholdDetail>('/households/me', { signal: controller.signal }),
      loadOwnRegistrations(controller.signal),
    ])
      .then(([household, regs]) => {
        if (!controller.signal.aborted) {
          setData(household)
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
    <div className="resident-workspace own-household-page">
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
          <section className="panel own-household-information" aria-labelledby="own-household-info-title">
            <header className="own-household-information-heading">
              <h2 id="own-household-info-title" className="own-household-section-title"><Info aria-hidden="true" />Thông tin hộ gia đình</h2>
              <Tooltip label="Cần ít nhất một thành viên khác đang cư trú để bàn giao vai trò chủ hộ" disabled={eligibleNextHeads.length > 0}>
                <Button variant="secondary" disabled={eligibleNextHeads.length === 0} onClick={() => setLifecycleModal({ kind: 'changeRepresentative' })}>
                  <AppIcon name="accounts" />Đổi chủ hộ
                </Button>
              </Tooltip>
            </header>
            <div className="own-household-summary">
              <StatCard label="Căn hộ hiện tại" icon={<AppIcon name="building" />} value={`Căn hộ ${data.apartment.code}`} />
              <StatCard label="Chủ hộ" icon={<AppIcon name="profile" />} value={data.representative?.fullName || 'Chưa ghi nhận'} />
              <StatCard label="Ngày chuyển vào" icon={<AppIcon name="calendar" />} tone="neutral" value={formatDate(data.moveInDate)} />
            </div>
          </section>

          <section className="panel own-household-members" aria-labelledby="own-household-members-title">
            <header className="own-household-members-heading">
              <h2 id="own-household-members-title" className="own-household-section-title"><AppIcon name="people" />Danh sách thành viên ({data.members.length})</h2>
              <div className="own-household-member-actions">
                <Button variant="secondary" onClick={() => setLifecycleModal({ kind: 'registration' })}><AppIcon name="registrations" />Đăng ký cư trú / tạm vắng</Button>
                <Button onClick={() => setEditor({ member: null, mode: 'add' })}><AppIcon name="addMember" />Thêm thành viên</Button>
              </div>
            </header>
            <Table
              caption="Thành viên của hộ gia đình"
              rows={data.members}
              rowKey={member => member.id}
              columns={[
                {
                  key: 'name',
                  title: 'Họ và tên',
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
                  render: member => <Badge tone={member.representative || member.relationship === 'HEAD' ? 'info' : 'neutral'}>{member.representative || member.relationship === 'HEAD' ? 'Chủ hộ' : member.relationship}</Badge>,
                },
                {
                  key: 'registration', title: 'Loại cư trú',
                  render: member => {
                    const types = memberRegistrationTypes(member.id, registrations?.items ?? [])
                    return types.length ? <div className="own-household-registration-tags">{types.map(type => <Badge key={type} tone={REGISTRATION_TYPE_TONES[type]}>{({ PERMANENT_RESIDENCE: 'Thường trú', TEMPORARY_RESIDENCE: 'Tạm trú', TEMPORARY_ABSENCE: 'Tạm vắng' })[type]}</Badge>)}</div> : <Badge>Chưa đăng ký</Badge>
                  },
                },
                {
                  key: 'active',
                  title: 'Trạng thái',
                  render: member => {
                    const hasActiveResidence = registrations?.items.some(
                      reg =>
                        reg.residentId === member.id &&
                        reg.effectiveState === 'EFFECTIVE' &&
                        (reg.registrationType === 'PERMANENT_RESIDENCE' || reg.registrationType === 'TEMPORARY_RESIDENCE'),
                    )
                    return (
                      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px', alignItems: 'center' }}>
                        <Badge tone={member.active ? 'success' : 'neutral'}>
                          {member.active ? 'Đang cư trú' : 'Đã rời hộ'}
                        </Badge>
                        {member.active && !hasActiveResidence && (
                          <Badge tone="warning">Chưa khai báo cư trú</Badge>
                        )}
                      </div>
                    )
                  },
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
                          <Tooltip label={member.representative ? 'Chủ hộ cần đổi chủ hộ hoặc gửi yêu cầu cả hộ chuyển đi' : `Gửi yêu cầu rời hộ cho ${member.fullName}`}>
                          <ActionButton
                            action={member.representative ? 'lock' : 'moveOut'}
                            variant="secondary"
                            disabled={member.representative}
                            title={member.representative ? 'Chủ hộ dùng nghiệp vụ Đổi chủ hộ hoặc Cả hộ chuyển đi' : 'Báo thành viên rời hộ'}
                            aria-label={`Báo rời hộ ${member.fullName}`}
                            onClick={() => setLifecycleModal({ kind: 'removeMember', member })}
                          >
                            Báo rời hộ
                          </ActionButton>
                          </Tooltip>
                        </>
                      )}
                    </RowActions>
                  ),
                },
              ]}
            />
            <p className="own-household-approval-note"><Info aria-hidden="true" /><span>
              Thông tin chính thức chỉ thay đổi khi được Ban quản trị phê duyệt (trừ số điện thoại cập nhật trực tiếp cho thành viên đang cư trú).
            </span></p>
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
                window.dispatchEvent(new Event(RESIDENT_REQUESTS_UPDATED))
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
                window.dispatchEvent(new Event(RESIDENT_REQUESTS_UPDATED))
                setAttempt(value => value + 1)
              }}
            />
          )}
        </>
      )}
    </div>
  )
}
