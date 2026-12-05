export const FEE_CODES = ['SERVICE', 'MANAGEMENT'] as const
export type FeeCode = typeof FEE_CODES[number]
export const FEE_LABELS: Record<FeeCode, string> = { SERVICE: 'Phí dịch vụ', MANAGEMENT: 'Phí quản lý' }
export const FEE_UNIT = 'đ/m²/tháng'
export const PERIOD_STATE_LABEL = { NOT_STARTED: 'Chưa bắt đầu', COLLECTING: 'Đang thu phí', PAUSED: 'Tạm dừng', ENDED: 'Đã kết thúc' } as const
export const PERIOD_STATE_TONE = { NOT_STARTED: 'neutral', COLLECTING: 'info', PAUSED: 'warning', ENDED: 'success' } as const
export type FeeType = {
  id: string; code: FeeCode; name: string; description: string | null
  calculationMethod: 'BY_AREA'; active: boolean; createdAt: string; updatedAt: string
}
export type FeePage = { items: FeeType[]; page: number; size: number; totalElements: number; totalPages: number }
export type FeePeriod = {
  id: string; year: number; month: number; displayName: string; status: 'OPEN' | 'CLOSED'
  pricingLockedAt: string | null; closedAt: string | null; createdBy: string; createdAt: string
  collectionStartedAt: string | null
  name: string; description: string | null; displayState: 'NOT_STARTED' | 'COLLECTING' | 'PAUSED' | 'ENDED'
  dueDate: string | null; expectedEndDate: string | null
  managementUnitPrice: string | null; serviceUnitPrice: string | null
  managementFeeState: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'
  serviceFeeState: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'
}
export type PeriodFeeItem = {
  id: string; feeTypeId: string; feeCode: string; feeName: string; feeActive: boolean
  unit: string; unitPrice: string; createdAt: string
}
export type FeePeriodDetail = { period: FeePeriod; items: PeriodFeeItem[] }
export type StartFeePeriodResult = { periodId: string; collectionStartedAt: string; invoiceCount: number; skippedApartmentCount: number; totalAmount: string }
export type FeePeriodPage = { items: FeePeriod[]; page: number; size: number; totalElements: number; totalPages: number }
