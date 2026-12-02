import { ActionButton } from '../../../components/ui/ActionButton'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatDate, formatDateTime } from '../../../lib/format'
import { Button } from '../../../components/ui/Button'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { PageState } from '../../../components/ui/PageState'
import { AppIcon } from '../../../components/ui/AppIcon'
import { OwnMemberModal } from '../../residents/components/OwnMemberModal'
import { OwnRequestDetails } from '../../residents/components/OwnRequestDetails'
import type { OwnRequest, OwnRequestsPage } from '../../residents/ownRequests'
import type { Resident } from '../../residents/types'
import type { HouseholdDetail } from '../types'

export function OwnHouseholdPage() {
  const [params, setParams] = useSearchParams()
  const [data, setData] = useState<HouseholdDetail | null>(null)
  const [requests, setRequests] = useState<OwnRequestsPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [noHousehold, setNoHousehold] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editor, setEditor] = useState<{ member: Resident | null; mode: 'add' | 'edit' | 'view' } | null>(null)
  const [request, setRequest] = useState<OwnRequest | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setNoHousehold(false); setData(null); setRequests(null)
    Promise.all([
      api<HouseholdDetail>('/households/me', { signal: controller.signal }),
      api<OwnRequestsPage>('/residence-requests/mine?status=PENDING&requestType=ADD_RESIDENT', { signal: controller.signal }),
    ]).then(([household, pending]) => { if (!controller.signal.aborted) { setData(household); setRequests(pending) } })
      .catch(cause => { if (!controller.signal.aborted) { setNoHousehold(cause instanceof ApiError && cause.status === 404); setError(cause instanceof Error ? cause.message : 'Không tải được hộ gia đình.') } })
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
    } else if (params.get('action') === 'add-member') { setEditor({ member: null, mode: 'add' }); setParams({}, { replace: true }) }
  }, [data, params, setParams])

  return <div className="resident-workspace">
    <section className="dashboard-intro apartments-intro">
      <div>
        <h1>Hộ gia đình</h1>
        <p className="description">Theo dõi thông tin căn hộ đang cư trú, thành viên hộ gia đình và các đề nghị bổ sung thành viên.</p>
      </div>
      {data && <Button onClick={() => setEditor({ member: null, mode: 'add' })}><AppIcon name="addMember" />Thêm thành viên</Button>}
    </section>
    {notice && <p className="profile-success" role="status">{notice}</p>}
    {loading ? <PageState kind="loading" title="Đang tải hộ gia đình…" /> : noHousehold ? <PageState kind="empty" title="Chưa có hộ gia đình đang cư trú" description="Tài khoản chưa gắn với hộ gia đình đang cư trú. Liên hệ Ban quản trị nếu cần kiểm tra." /> : error ? <PageState kind="error" title="Không tải được hộ gia đình" description={error} onRetry={() => setAttempt(value => value + 1)} /> : data && <>
      <section className="panel resident-household-summary" aria-label="Thông tin tổng quan hộ gia đình"><dl>
        <div><dt>Căn hộ hiện tại</dt><dd>Căn hộ {data.apartment.code}</dd></div>
        <div><dt>Chủ hộ</dt><dd>{data.representative?.fullName || 'Chưa ghi nhận'}</dd></div>
        <div><dt>Ngày chuyển vào</dt><dd>{formatDate(data.moveInDate)}</dd></div>
        <div><dt>Số nhân khẩu đang ở</dt><dd>{data.memberCount} người</dd></div>
        <div><dt>Yêu cầu chờ duyệt</dt><dd>{requests?.statistics.PENDING ?? 0} yêu cầu</dd></div>
      </dl></section>
      <section className="panel"><h2 className="apartment-section-heading"><AppIcon name="people" />Danh sách thành viên</h2>
        <Table caption="Thành viên của hộ gia đình" rows={data.members} rowKey={member => member.id} columns={[
          { key: 'name', title: 'Thành viên', render: member => <div className="resident-member-name"><span className="account-avatar" aria-hidden="true">{member.fullName.charAt(0)}</span><strong>{member.fullName}</strong></div> },
          { key: 'birthDate', title: 'Ngày sinh', render: member => formatDate(member.birthDate) },
          { key: 'relationship', title: 'Quan hệ', render: member => member.relationship === 'HEAD' ? <Badge>Chủ hộ</Badge> : member.relationship },
          { key: 'phone', title: 'Số điện thoại', render: member => member.phone || '—' },
          { key: 'active', title: 'Tình trạng', render: member => <Badge tone={member.active ? 'success' : 'neutral'}>{member.active ? 'Đang cư trú' : 'Đã rời hộ'}</Badge> },
          {
            key: 'actions',
            title: 'Thao tác',
            render: member => (
              <div className="apartment-row-actions">
                <ActionButton action="view" variant="secondary" aria-label={`Chi tiết ${member.fullName}`} onClick={() => setEditor({ member, mode: 'view' })}>Chi tiết</ActionButton>
                {member.active && (
                  <ActionButton action="edit" variant="secondary" aria-label={`Chỉnh sửa ${member.fullName}`} onClick={() => setEditor({ member, mode: 'edit' })}>Chỉnh sửa</ActionButton>
                )}
              </div>
            ),
          },
        ]} />
        <p className="ui-hint">Thông tin chính thức chỉ thay đổi khi được Ban quản trị phê duyệt (trừ số điện thoại cập nhật trực tiếp cho thành viên đang cư trú).</p>
      </section>
      <section className="panel"><div className="panel-heading"><h2 className="apartment-section-heading"><AppIcon name="history" />Yêu cầu thêm thành viên chờ duyệt</h2><Link className="apartment-link" to="/my-requests?status=PENDING">Xem yêu cầu của tôi <AppIcon name="next" /></Link></div>
        {requests?.items.length ? <Table caption="Thành viên đề nghị bổ sung, chưa tính vào nhân khẩu" rows={requests.items} rowKey={item => item.id} columns={[
          { key: 'name', title: 'Họ và tên đề nghị', render: item => <strong>{item.residentName}</strong> },
          { key: 'created', title: 'Ngày gửi', render: item => formatDateTime(item.createdAt) },
          { key: 'status', title: 'Trạng thái', render: () => <Badge tone="warning">Chờ duyệt</Badge> },
          { key: 'detail', title: 'Thao tác', render: item => <ActionButton action="view" variant="secondary" onClick={() => setRequest(item)}>Chi tiết</ActionButton> },
        ]} /> : <p className="description">Không có yêu cầu thêm thành viên đang chờ duyệt.</p>}
        {(requests?.totalElements || 0) > 20 && <Link className="apartment-link" to="/my-requests?status=PENDING">Xem tất cả yêu cầu chờ duyệt <AppIcon name="next" /></Link>}
      </section>
      {editor && <OwnMemberModal key={`${editor.mode}-${editor.member?.id || 'new'}`} household={data} member={editor.member} mode={editor.mode} onClose={() => setEditor(null)} onSaved={message => { setEditor(null); setNotice(message); setAttempt(value => value + 1) }} />}
    </>}
    {request && <OwnRequestDetails request={request} onClose={() => setRequest(null)} />}
  </div>
}
