import { Modal } from '../../../components/ui/Modal'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { formatDate, formatDateTime } from '../../../lib/format'
import { GENDER_LABELS, REGISTRATION_TYPE_LABELS } from '../types'
import {
  parseRequestPayload,
  REQUEST_LABELS,
  REQUEST_TONES,
  REQUEST_TYPE_LABELS,
} from '../ownRequests'
import type { MemberDetails, OwnRequest } from '../ownRequests'
import { typeLabels } from '../../vehicles/types'
import '../request-details.css'

function MemberDetailsList({ data }: { data: MemberDetails }) {
  return (
    <dl className="event-snapshot-list">
      <div><dt>Họ và tên</dt><dd>{data.fullName || 'Chưa có'}</dd></div>
      <div><dt>Ngày sinh</dt><dd>{formatDate(data.birthDate)}</dd></div>
      <div><dt>Giới tính</dt><dd>{data.gender ? GENDER_LABELS[data.gender] : 'Chưa ghi nhận'}</dd></div>
      <div><dt>Quan hệ với chủ hộ</dt><dd>{data.relationship === 'HEAD' ? 'Chủ hộ' : data.relationship || 'Chưa có'}</dd></div>
      <div><dt>Số CCCD / Định danh</dt><dd>{data.identityNumber || 'Chưa ghi nhận'}</dd></div>
    </dl>
  )
}

export function RequestDetailsBody({ request }: { request: OwnRequest }) {
  const parsed = parseRequestPayload(request)
  return (
    <div className="request-details">
      <div className="resident-modal-context">
        <div>
          <strong>{REQUEST_TYPE_LABELS[request.requestType] || request.requestType}</strong>
          {(request.apartmentCode || (!parsed.vehicle && (request.residentName || request.headName))) && <div className="muted">
            {[request.apartmentCode ? `Căn hộ ${request.apartmentCode}` : '', !parsed.vehicle ? request.residentName || request.headName || 'Hộ gia đình' : ''].filter(Boolean).join(' · ')}
          </div>}
        </div>
        <Badge tone={REQUEST_TONES[request.status]}>{REQUEST_LABELS[request.status]}</Badge>
      </div>

      {parsed.kind === 'UPDATE_RESIDENT' && parsed.beforeDetails && parsed.details ? (
        <div className="event-snapshot-grid">
          <div className="event-snapshot-box">
            <h3>Hồ sơ trước yêu cầu</h3>
            <MemberDetailsList data={parsed.beforeDetails} />
          </div>
          <div className="event-snapshot-box">
            <h3>Thông tin đề nghị cập nhật</h3>
            <MemberDetailsList data={parsed.details} />
          </div>
        </div>
      ) : (
        <dl className="account-details">
          {request.apartmentCode && <div><dt>Căn hộ</dt><dd>{request.apartmentCode}</dd></div>}
          {request.headName && <div><dt>Chủ hộ</dt><dd>{request.headName}</dd></div>}
          {parsed.vehicle && <>
            <div><dt>Biển số</dt><dd>{parsed.vehicle.licensePlate}</dd></div>
            <div><dt>Loại phương tiện</dt><dd>{typeLabels[parsed.vehicle.vehicleType as keyof typeof typeLabels] || parsed.vehicle.vehicleType}</dd></div>
            <div><dt>Ngày bắt đầu gửi xe</dt><dd>{formatDate(parsed.vehicle.startDate)}</dd></div>
            {parsed.vehicle.endDate && <div><dt>Ngày ngừng gửi đề nghị</dt><dd>{formatDate(parsed.vehicle.endDate)}</dd></div>}
          </>}
          {parsed.details && parsed.kind === 'ADD_RESIDENT' && (
            <>
              <div><dt>Họ và tên</dt><dd>{parsed.details.fullName}</dd></div>
              <div><dt>Ngày sinh</dt><dd>{formatDate(parsed.details.birthDate)}</dd></div>
              <div><dt>Giới tính</dt><dd>{parsed.details.gender ? GENDER_LABELS[parsed.details.gender] : 'Chưa ghi nhận'}</dd></div>
              <div><dt>Quan hệ với chủ hộ</dt><dd>{parsed.details.relationship === 'HEAD' ? 'Chủ hộ' : parsed.details.relationship}</dd></div>
              <div><dt>Số CCCD / Định danh</dt><dd>{parsed.details.identityNumber || 'Chưa ghi nhận'}</dd></div>
              {parsed.addition && (
                <>
                  <div><dt>Số điện thoại</dt><dd>{parsed.addition.phone || 'Chưa ghi nhận'}</dd></div>
                  <div><dt>Ngày bắt đầu sinh sống</dt><dd>{formatDate(parsed.addition.startDate)}</dd></div>
                  <div><dt>Ghi chú</dt><dd>{parsed.addition.note || 'Không có'}</dd></div>
                </>
              )}
            </>
          )}
          {parsed.details && parsed.kind === 'UPDATE_RESIDENT' && (
            <>
              <div><dt>Họ và tên</dt><dd>{parsed.details.fullName}</dd></div>
              <div><dt>Ngày sinh</dt><dd>{formatDate(parsed.details.birthDate)}</dd></div>
              <div><dt>Giới tính</dt><dd>{parsed.details.gender ? GENDER_LABELS[parsed.details.gender] : 'Chưa ghi nhận'}</dd></div>
              <div><dt>Quan hệ với chủ hộ</dt><dd>{parsed.details.relationship === 'HEAD' ? 'Chủ hộ' : parsed.details.relationship}</dd></div>
              <div><dt>Số CCCD / Định danh</dt><dd>{parsed.details.identityNumber || 'Chưa ghi nhận'}</dd></div>
            </>
          )}
          {parsed.removeMember && (
            <>
              <div><dt>Thành viên rời hộ</dt><dd>{parsed.removeMember.residentName || request.residentName}</dd></div>
              <div><dt>Ngày hiệu lực rời hộ</dt><dd>{formatDate(parsed.removeMember.effectiveDate)}</dd></div>
            </>
          )}
          {parsed.changeRepresentative && (
            <>
              <div><dt>Thành viên làm chủ hộ mới</dt><dd>{parsed.changeRepresentative.candidateName || request.residentName}</dd></div>
              <div><dt>Chủ hộ cũ rời hộ</dt><dd>{parsed.changeRepresentative.previousHeadMoveOut ? 'Có — rời hộ' : 'Không — tiếp tục cư trú'}</dd></div>
              {!parsed.changeRepresentative.previousHeadMoveOut && (
                <div><dt>Quan hệ mới của chủ hộ cũ</dt><dd>{parsed.changeRepresentative.previousHeadRelationship || 'Thành viên'}</dd></div>
              )}
              <div><dt>Ngày hiệu lực đề nghị</dt><dd>{formatDate(parsed.changeRepresentative.effectiveDate)}</dd></div>
            </>
          )}
          {parsed.moveOutHousehold && (
            <div><dt>Ngày chuyển đi dự kiến</dt><dd>{formatDate(parsed.moveOutHousehold.moveOutDate)}</dd></div>
          )}
          {parsed.registration && (
            <>
              <div><dt>Hình thức đăng ký</dt><dd>{REGISTRATION_TYPE_LABELS[parsed.registration.registrationType]}</dd></div>
              <div><dt>Nhân khẩu</dt><dd>{parsed.registration.residentName || request.residentName}</dd></div>
              {parsed.registration.newResident && (
                <>
                  <div><dt>Ngày sinh khách tạm trú</dt><dd>{formatDate(parsed.registration.newResident.birthDate)}</dd></div>
                  <div><dt>Giới tính</dt><dd>{parsed.registration.newResident.gender ? GENDER_LABELS[parsed.registration.newResident.gender] : 'Chưa ghi nhận'}</dd></div>
                  <div><dt>Quan hệ với chủ hộ</dt><dd>{parsed.registration.newResident.relationship}</dd></div>
                  <div><dt>Số CCCD / Định danh</dt><dd>{parsed.registration.newResident.identityNumber || 'Chưa ghi nhận'}</dd></div>
                  {parsed.registration.newResident.phone && <div><dt>Số điện thoại</dt><dd>{parsed.registration.newResident.phone}</dd></div>}
                </>
              )}
              <div><dt>Từ ngày</dt><dd>{formatDate(parsed.registration.startDate)}</dd></div>
              <div><dt>Đến ngày</dt><dd>{parsed.registration.endDate ? formatDate(parsed.registration.endDate) : 'Không thời hạn'}</dd></div>
              {parsed.registration.addressOrDestination && (
                <div><dt>Địa chỉ / Nơi đến</dt><dd>{parsed.registration.addressOrDestination}</dd></div>
              )}
            </>
          )}
        </dl>
      )}

      <h3 className="request-details-section-title">Thông tin xử lý</h3>
      <dl className="account-details request-details-processing">
        <div><dt>Lý do yêu cầu</dt><dd>{request.reason}</dd></div>
        {request.requestedByName && <div><dt>Người gửi</dt><dd>{request.requestedByName}</dd></div>}
        <div><dt>Ngày gửi</dt><dd>{formatDateTime(request.createdAt)}</dd></div>
        {request.reviewedByName && <div><dt>Người duyệt</dt><dd>{request.reviewedByName}</dd></div>}
        {request.reviewedAt && <div><dt>Ngày xét duyệt</dt><dd>{formatDateTime(request.reviewedAt)}</dd></div>}
        {request.reviewNote && (
          <div><dt>{request.status === 'REJECTED' ? 'Lý do từ chối' : 'Ý kiến Ban quản trị'}</dt><dd>{request.reviewNote}</dd></div>
        )}
      </dl>
    </div>
  )
}

export function OwnRequestDetails({ request, onClose }: { request: OwnRequest; onClose: () => void }) {
  return (
    <Modal open title={`Yêu cầu #${request.id}`} onClose={onClose}>
      <RequestDetailsBody request={request} />
      <div className="ui-modal-actions"><Button variant="secondary" onClick={onClose}>Đóng</Button></div>
    </Modal>
  )
}
