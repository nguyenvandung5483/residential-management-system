import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatDate, formatDateTime } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ResidentFormModal } from '../../residents/components/ResidentFormModal'
import { GENDER_LABELS, RESIDENT_STATUS_LABELS, RESIDENT_STATUS_TONES } from '../../residents/types'
import type { Resident } from '../../residents/types'
import { HouseholdEditModal } from '../components/HouseholdEditModal'
import { ChangeRepresentativeModal } from '../components/ChangeRepresentativeModal'
import type { HouseholdDetail } from '../types'

export function HouseholdDetailPage() {
  const { id } = useParams()
  const location = useLocation()
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'

  const [data, setData] = useState<HouseholdDetail | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const [editingHousehold, setEditingHousehold] = useState(false)
  const [changingRep, setChangingRep] = useState(false)
  const [residentEditor, setResidentEditor] = useState<{ resident: Resident | null } | null>(null)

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

  return <>
    <Link className="apartment-back-link" to="/households">← Danh sách hộ gia đình</Link>
    {loading ? <PageState kind="loading" title="Đang tải hộ gia đình…" />
      : notFound ? <PageState kind="empty" title="Không tìm thấy hộ gia đình" description="Hộ gia đình không tồn tại hoặc bạn không có quyền truy cập." />
      : error ? <PageState kind="error" title="Không tải được hộ gia đình" description={error} onRetry={() => setAttempt(v => v + 1)} />
      : data && <>
        <section className="dashboard-intro apartments-intro">
          <div>
            <p className="eyebrow">HỒ SƠ HỘ GIA ĐÌNH</p>
            <h1>Hộ gia đình {data.code}</h1>
            <p className="description">
              {data.apartment ? <>Căn hộ <Link className="apartment-link" to={`/apartments/${data.apartment.id}`}>{data.apartment.code}</Link> · Tầng {data.apartment.floor}</> : 'Hộ không còn gắn căn hộ hiện tại'}
            </p>
          </div>
          {admin && data.status === 'ACTIVE' && (
            <div className="apartment-row-actions">
              <Button variant="secondary" onClick={() => { setNotice(''); setEditingHousehold(true) }}>Sửa thông tin hộ</Button>
              <Button variant="secondary" onClick={() => { setNotice(''); setChangingRep(true) }} disabled={data.members.length < 2}>
                Đổi người đại diện
              </Button>
              <Button onClick={() => { setNotice(''); setResidentEditor({ resident: null }) }}>Thêm thành viên</Button>
            </div>
          )}
        </section>

        {notice && <p className="profile-success" role="status">{notice}</p>}

        <div className="dashboard-grid apartment-detail-grid">
          <section className="panel" aria-labelledby="household-details-title">
            <div className="panel-heading">
              <h2 id="household-details-title">Thông tin hộ</h2>
              <Badge tone={data.status === 'ACTIVE' ? 'success' : 'neutral'}>{data.status === 'ACTIVE' ? 'Đang cư trú' : 'Đã chuyển đi'}</Badge>
            </div>
            <dl className="account-details">
              <div><dt>Mã hộ</dt><dd>{data.code}</dd></div>
              <div><dt>Căn hộ</dt><dd>{data.apartment ? <Link className="apartment-link" to={`/apartments/${data.apartment.id}`}>{data.apartment.code} (Tầng {data.apartment.floor})</Link> : 'Chưa gắn căn hộ'}</dd></div>
              <div><dt>Số thành viên hiện tại</dt><dd>{data.memberCount}</dd></div>
              <div><dt>Ngày chuyển vào</dt><dd>{formatDate(data.moveInDate)}</dd></div>
              <div><dt>Ghi chú</dt><dd>{data.note || 'Không có'}</dd></div>
              <div><dt>Ngày tạo</dt><dd>{formatDateTime(data.createdAt)}</dd></div>
            </dl>
          </section>

          <section className="panel" aria-labelledby="household-rep-title">
            <div className="panel-heading">
              <h2 id="household-rep-title">Người đại diện</h2>
              <Badge>Đại diện hộ</Badge>
            </div>
            {data.representative ? (
              <dl className="account-details">
                <div><dt>Họ và tên</dt><dd>{data.representative.fullName}</dd></div>
                <div><dt>Số điện thoại</dt><dd>{data.representative.phone || 'Chưa cập nhật'}</dd></div>
                <div><dt>Số CCCD / Định danh</dt><dd>{data.representative.nationalId || 'Chưa cập nhật'}</dd></div>
              </dl>
            ) : (
              <p className="description">Chưa có thông tin người đại diện.</p>
            )}
          </section>

          <section className="panel apartment-household-panel" aria-labelledby="household-members-title">
            <div className="panel-heading">
              <h2 id="household-members-title">Danh sách thành viên hiện tại ({data.members.length})</h2>
              {admin && data.status === 'ACTIVE' && (
                <Button variant="secondary" onClick={() => { setNotice(''); setResidentEditor({ resident: null }) }}>Thêm thành viên</Button>
              )}
            </div>
            <Table caption="Thành viên hiện tại của hộ gia đình" rows={data.members} rowKey={member => member.id}
              columns={[
                {
                  key: 'fullName',
                  title: 'Họ và tên',
                  render: member => <><strong>{member.fullName}</strong>{member.representative && <span className="user-own-label">Đại diện</span>}</>,
                },
                { key: 'dateOfBirth', title: 'Ngày sinh', render: member => formatDate(member.dateOfBirth) },
                { key: 'gender', title: 'Giới tính', render: member => member.gender ? GENDER_LABELS[member.gender] : '—' },
                { key: 'relationship', title: 'Quan hệ', render: member => member.relationship },
                { key: 'phone', title: 'SĐT', render: member => member.phone || 'Chưa có' },
                { key: 'nationalId', title: 'CCCD/Định danh', render: member => member.nationalId || 'Chưa có' },
                {
                  key: 'status',
                  title: 'Trạng thái cư trú',
                  render: member => <Badge tone={RESIDENT_STATUS_TONES[member.status]}>{RESIDENT_STATUS_LABELS[member.status]}</Badge>,
                },
                ...(admin && data.status === 'ACTIVE' ? [{
                  key: 'actions',
                  title: 'Thao tác',
                  render: (member: Resident) => (
                    <Button variant="secondary" aria-label={`Sửa thông tin ${member.fullName}`}
                      onClick={() => { setNotice(''); setResidentEditor({ resident: member }) }}>Sửa</Button>
                  ),
                }] : []),
              ]} />
          </section>
        </div>

        {editingHousehold && (
          <HouseholdEditModal household={data} onClose={() => setEditingHousehold(false)}
            onSaved={updated => {
              setData(updated)
              setEditingHousehold(false)
              setNotice('Đã cập nhật thông tin hộ gia đình.')
            }} />
        )}
        {changingRep && (
          <ChangeRepresentativeModal household={data} onClose={() => setChangingRep(false)}
            onSaved={updated => {
              setData(updated)
              setChangingRep(false)
              setNotice(`Đã đổi người đại diện sang ${updated.representative?.fullName}.`)
            }} />
        )}
        {residentEditor && (
          <ResidentFormModal resident={residentEditor.resident}
            fixedHousehold={{ id: data.id, code: data.code, apartmentCode: data.apartment?.code }}
            onClose={() => setResidentEditor(null)}
            onSaved={saved => {
              setResidentEditor(null)
              setNotice(residentEditor.resident ? `Đã cập nhật cư dân ${saved.fullName}.` : `Đã thêm thành viên ${saved.fullName}.`)
              setAttempt(v => v + 1)
            }} />
        )}
      </>}
  </>
}
