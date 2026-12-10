import { Link } from 'react-router'
import { Badge } from '../../../components/ui/Badge'
import { formatDate, formatDateTime, formatMoney } from '../../../lib/format'
import { HouseholdRecords } from './HouseholdRecords'
import { householdAction } from '../householdNavigation'
import { EFFECTIVE_STATE_LABELS, EFFECTIVE_STATE_TONES, REGISTRATION_TYPE_LABELS } from '../../residents/types'
import type { ResidenceRegistration } from '../../residents/types'
import type { Receipt } from '../../receipts/types'

export function HouseholdRegistrations({ householdId, active }: { householdId: string; active: boolean }) {
  return <HouseholdRecords<ResidenceRegistration> key={householdId} title="Hồ sơ cư trú của hộ" endpoint={`/residence-registrations?householdId=${encodeURIComponent(householdId)}&sort=createdAt,desc`}
    actions={active && <Link className="ui-button ui-button--primary" to={householdAction('/residence-registrations', householdId, 'residency', { action: 'create' })}>Đăng ký cư trú / tạm vắng</Link>}
    columns={[
      { key: 'resident', title: 'Nhân khẩu', render: record => record.residentName },
      { key: 'type', title: 'Loại đăng ký', render: record => REGISTRATION_TYPE_LABELS[record.registrationType] },
      { key: 'start', title: 'Từ ngày', render: record => formatDate(record.startDate) },
      { key: 'end', title: 'Đến ngày', render: record => formatDate(record.endDate) },
      { key: 'status', title: 'Trạng thái', render: record => <Badge tone={EFFECTIVE_STATE_TONES[record.effectiveState]}>{EFFECTIVE_STATE_LABELS[record.effectiveState]}</Badge> },
      { key: 'detail', title: 'Thao tác', render: record => <Link className="apartment-link" to={householdAction('/residence-registrations', householdId, 'residency', { registrationId: record.id })}>Xem chi tiết</Link> },
    ]} />
}

export function HouseholdContributions({ householdId }: { householdId: string }) {
  return <HouseholdRecords<Receipt> key={householdId} title="Lịch sử đóng góp của hộ" endpoint={`/receipts?householdId=${encodeURIComponent(householdId)}&receiptType=DONATION&sort=paidAt,desc`} columns={[
    { key: 'code', title: 'Mã phiếu thu', render: receipt => receipt.receiptCode },
    { key: 'title', title: 'Khoản đóng góp', render: receipt => receipt.title },
    { key: 'payer', title: 'Người đóng góp', render: receipt => receipt.payerName },
    { key: 'paidAt', title: 'Ngày đóng góp', render: receipt => formatDateTime(receipt.paidAt) },
    { key: 'amount', title: 'Số tiền', render: receipt => formatMoney(receipt.amount) },
    { key: 'detail', title: 'Thao tác', render: receipt => <Link className="apartment-link" to={householdAction('/receipts', householdId, 'contributions', { receiptType: 'DONATION', receiptId: receipt.id })}>Xem phiếu thu</Link> },
  ]} />
}
