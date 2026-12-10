import { api } from '../../lib/api'
import type { FeePeriod, StartFeePeriodResult } from './types'

export function canStartPeriod(period: FeePeriod) {
  return period.status === 'OPEN' && period.displayState === 'NOT_STARTED' && !period.pricingLockedAt && !period.collectionStartedAt
}

export function startBlockedReason(period: FeePeriod) {
  if (!canStartPeriod(period)) return 'Đợt thu đã bắt đầu hoặc đã kết thúc.'
  const kind = period.periodType ?? 'MONTHLY_GENERAL'
  if (kind === 'UTILITY') {
    if ((period.utilityReadingCount ?? 0) === 0) return 'Cần nhập chỉ số Điện – Nước từ Excel trước khi bắt đầu thu.'
  } else if (kind === 'SPECIAL') {
    if ((period.feeItemCount ?? 0) === 0) return 'Cần bổ sung ít nhất 1 khoản phí trước khi bắt đầu thu.'
  } else if (period.serviceFeeState !== 'APPLIES' || period.managementFeeState !== 'APPLIES') {
    return 'Cần đủ Phí dịch vụ và Phí quản lý trước khi bắt đầu thu.'
  }
  if (!period.dueDate || !period.expectedEndDate) return 'Cần thiết lập hạn thanh toán và ngày kết thúc dự kiến.'
  return undefined
}

export async function startFeePeriod(periodId: string, payerChoices: { apartmentId: string; optionKey: string }[] = []): Promise<StartFeePeriodResult> {
  const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
  return api<StartFeePeriodResult>(`/fee-periods/${periodId}/start`, { method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify({ payerChoices }) })
}
