export const FEE_CODES = ['SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR'] as const
export type FeeCode = typeof FEE_CODES[number]
export const FEE_LABELS: Record<FeeCode, string> = { SERVICE: 'Phí dịch vụ', MANAGEMENT: 'Phí quản lý', PARKING_MOTORBIKE: 'Phí gửi xe máy', PARKING_CAR: 'Phí gửi ô tô' }
export const FEE_UNIT = 'đ/m²/tháng'
export function unitLabel(unit: string) { return unit === 'VND/VEHICLE/MONTH' || unit === 'BY_VEHICLE' ? 'đ/xe/tháng' : unit === 'VND/M2/MONTH' || unit === 'BY_AREA' ? FEE_UNIT : unit }
export function feeUnit(fee: Pick<FeeType, 'calculationMethod'>) { return unitLabel(fee.calculationMethod) }
export const PERIOD_STATE_LABEL = { NOT_STARTED: 'Chưa bắt đầu', COLLECTING: 'Đang thu phí', PAUSED: 'Tạm dừng', ENDED: 'Đã kết thúc' } as const
export const PERIOD_STATE_TONE = { NOT_STARTED: 'neutral', COLLECTING: 'info', PAUSED: 'warning', ENDED: 'success' } as const
export type FeeType = {
  id: string; code: FeeCode; name: string; description: string | null
  calculationMethod: 'BY_AREA' | 'BY_VEHICLE'; unit?: string; defaultUnitPrice?: string | null; active: boolean; createdAt: string; updatedAt: string
}
export type FeePage = { items: FeeType[]; page: number; size: number; totalElements: number; totalPages: number }
export type FeePeriod = {
  id: string; year: number; month: number; displayName: string; status: 'OPEN' | 'CLOSED'
  pricingLockedAt: string | null; closedAt: string | null; createdBy: string; createdAt: string
  collectionStartedAt: string | null
  name: string; description: string | null; displayState: 'NOT_STARTED' | 'COLLECTING' | 'PAUSED' | 'ENDED'
  dueDate: string | null; expectedEndDate: string | null
  managementUnitPrice: string | null; serviceUnitPrice: string | null
  serviceMonth?: string
  householdMonthlyBilling?: boolean
  motorbikeUnitPrice?: string | null; carUnitPrice?: string | null
  motorbikeFeeState?: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'; carFeeState?: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'
  managementFeeState: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'
  serviceFeeState: 'NOT_CONFIGURED' | 'APPLIES' | 'NOT_APPLICABLE'
}
export type PeriodFeeItem = {
  id: string; feeTypeId: string; feeCode: string; feeName: string; feeActive: boolean
  unit: string; unitPrice: string; createdAt: string
  calculationMethod?: 'BY_AREA' | 'BY_VEHICLE'
}
export type FeePeriodDetail = { period: FeePeriod; items: PeriodFeeItem[] }
export type StartFeePeriodResult = { periodId: string; collectionStartedAt: string; invoiceCount: number; skippedApartmentCount: number; totalAmount: string }
export type FeePeriodPage = { items: FeePeriod[]; page: number; size: number; totalElements: number; totalPages: number }
