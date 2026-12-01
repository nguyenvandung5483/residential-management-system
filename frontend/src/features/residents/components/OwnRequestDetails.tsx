import { Modal } from '../../../components/ui/Modal'
import { Badge } from '../../../components/ui/Badge'
import { formatDate, formatDateTime } from '../../../lib/format'
import { GENDER_LABELS } from '../types'
import { requestPayload, REQUEST_LABELS, REQUEST_TONES } from '../ownRequests'
import type { OwnRequest } from '../ownRequests'

export function OwnRequestDetails({ request, onClose }: { request: OwnRequest; onClose: () => void }) {
  const { details, addition } = requestPayload(request)
  return <Modal open title={`Yêu cầu #${request.id}`} onClose={onClose}>
    <Badge tone={REQUEST_TONES[request.status]}>{REQUEST_LABELS[request.status]}</Badge>
    <dl className="account-details">
      <div><dt>Loại yêu cầu</dt><dd>{request.requestType === 'ADD_RESIDENT' ? 'Thêm thành viên' : 'Cập nhật nhân khẩu'}</dd></div>
      <div><dt>Họ và tên</dt><dd>{details.fullName}</dd></div>
      <div><dt>Ngày sinh</dt><dd>{formatDate(details.birthDate)}</dd></div>
      <div><dt>Giới tính</dt><dd>{details.gender ? GENDER_LABELS[details.gender] : 'Chưa ghi nhận'}</dd></div>
      <div><dt>Quan hệ với chủ hộ</dt><dd>{details.relationship === 'HEAD' ? 'Chủ hộ' : details.relationship}</dd></div>
      <div><dt>CCCD</dt><dd>{details.identityNumber || 'Chưa ghi nhận'}</dd></div>
      {addition && <><div><dt>Số điện thoại</dt><dd>{addition.phone || 'Chưa ghi nhận'}</dd></div><div><dt>Ngày bắt đầu sinh sống</dt><dd>{formatDate(addition.startDate)}</dd></div><div><dt>Ghi chú</dt><dd>{addition.note || 'Không có'}</dd></div></>}
      <div><dt>Lý do yêu cầu</dt><dd>{request.reason}</dd></div><div><dt>Ngày gửi</dt><dd>{formatDateTime(request.createdAt)}</dd></div>
      {request.reviewedAt && <div><dt>Ngày xét duyệt</dt><dd>{formatDateTime(request.reviewedAt)}</dd></div>}
      {request.reviewNote && <div><dt>{request.status === 'REJECTED' ? 'Lý do từ chối' : 'Ý kiến Ban quản trị'}</dt><dd>{request.reviewNote}</dd></div>}
    </dl>
  </Modal>
}
