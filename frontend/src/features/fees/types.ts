export const FEE_CODES = ['SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR', 'ELECTRICITY', 'WATER', 'INTERNET', 'MAINTENANCE', 'EXTRA_FEE'] as const
export type FeeCode = typeof FEE_CODES[number]
export const FEE_LABELS: Record<FeeCode, string> = {
  SERVICE: 'Phí dịch vụ',
  MANAGEMENT: 'Phí quản lý',
  PARKING_MOTORBIKE: 'Phí gửi xe máy',
  PARKING_CAR: 'Phí gửi ô tô',
  ELECTRICITY: 'Tiền điện sinh hoạt',
  WATER: 'Tiền nước sạch sinh hoạt',
  INTERNET: 'Phí Internet / Wifi',
  MAINTENANCE: 'Phí bảo trì chung cư',
  EXTRA_FEE: 'Khoản thu riêng khác',
}
export const FEE_UNIT = 'đ/m²/tháng'
export function unitLabel(unit: string) {
  if (unit === 'VND/VEHICLE/MONTH' || unit === 'BY_VEHICLE') return 'đ/xe/tháng'
  if (unit === 'VND/HOUSEHOLD' || unit === 'BY_HOUSEHOLD') return 'đ/hộ'
  if (unit === 'VND/M2/MONTH' || unit === 'BY_AREA') return FEE_UNIT
  if (unit === 'VND/kWh') return 'đ/kWh'
  if (unit === 'VND/m3') return 'đ/m³'
  if (unit === 'BY_METER') return 'Theo bậc thang'
  return unit
}
export function feeUnit(fee: Pick<FeeType, 'code' | 'calculationMethod' | 'unit'>) {
  if (fee.unit) return unitLabel(fee.unit)
  return unitLabel(fee.calculationMethod)
}
export const PERIOD_STATE_LABEL = { NOT_STARTED: 'Chưa bắt đầu', COLLECTING: 'Đang thu phí', PAUSED: 'Tạm dừng', ENDED: 'Đã kết thúc' } as const
export const PERIOD_STATE_TONE = { NOT_STARTED: 'neutral', COLLECTING: 'info', PAUSED: 'warning', ENDED: 'success' } as const
export type FeePeriodType = 'MONTHLY_GENERAL' | 'UTILITY' | 'SPECIAL'
export const PERIOD_TYPE_LABEL: Record<FeePeriodType, string> = {
  MONTHLY_GENERAL: 'Cố định hàng tháng',
  UTILITY: 'Điện – Nước',
  SPECIAL: 'Thu đột xuất',
}
export const PERIOD_TYPE_OPTION_LABEL: Record<FeePeriodType, string> = {
  MONTHLY_GENERAL: 'Đợt thu cố định hàng tháng (Quản lý, Dịch vụ, Gửi xe, Internet)',
  UTILITY: 'Đợt thu Điện – Nước bậc thang riêng',
  SPECIAL: 'Đợt thu đột xuất (Bảo trì, Sửa chữa, Phát sinh...)',
}
export const PERIOD_TYPE_TONE: Record<FeePeriodType, 'info' | 'warning' | 'neutral'> = {
  MONTHLY_GENERAL: 'info',
  UTILITY: 'warning',
  SPECIAL: 'neutral',
}
export type FeeType = {
  id: string; code: FeeCode; name: string; description: string | null
  calculationMethod: 'BY_AREA' | 'BY_VEHICLE' | 'BY_METER' | 'BY_HOUSEHOLD'; unit?: string; defaultUnitPrice?: string | null; active: boolean; createdAt: string; updatedAt: string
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
  periodType?: FeePeriodType
  feeItemCount?: number
  utilityReadingCount?: number
}
export type PeriodFeeItem = {
  id: string; feeTypeId: string; feeCode: string; feeName: string; feeActive: boolean
  unit: string; unitPrice: string; createdAt: string
  calculationMethod?: 'BY_AREA' | 'BY_VEHICLE' | 'BY_METER' | 'BY_HOUSEHOLD'
  customName?: string | null
}
export type FeePeriodDetail = { period: FeePeriod; items: PeriodFeeItem[] }
export type StartFeePeriodResult = { periodId: string; collectionStartedAt: string; invoiceCount: number; skippedApartmentCount: number; totalAmount: string }
export type FeePeriodPage = { items: FeePeriod[]; page: number; size: number; totalElements: number; totalPages: number }
