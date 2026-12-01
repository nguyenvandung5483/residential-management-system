export type Gender = 'MALE' | 'FEMALE' | 'OTHER'

export type Resident = {
  id: string
  householdId: string
  apartmentId: string
  apartmentCode: string
  householdMoveInDate: string | null
  householdMoveOutDate: string | null
  fullName: string
  birthDate: string
  gender: Gender
  relationship: string
  representative: boolean
  phone: string | null
  identityNumber: string | null
  active: boolean
  note: string | null
  createdAt: string
  updatedAt: string
}

export type ResidentPage = {
  items: Resident[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type ResidenceEventType =
  | 'MOVE_IN'
  | 'MOVE_OUT'
  | 'TRANSFER_HOUSEHOLD'
  | 'TRANSFER_APARTMENT'
  | 'UPDATE'
  | 'CHANGE_REPRESENTATIVE'
  | 'REGISTER_RESIDENCE'
  | 'END_REGISTRATION'

export type ResidenceEvent = {
  id: string
  residentId: string | null
  residentName: string | null
  householdId: string | null
  apartmentId: string | null
  apartmentCode: string | null
  eventType: ResidenceEventType
  effectiveDate: string
  reason: string
  beforeSnapshot: string | null
  afterSnapshot: string | null
  recordedById: string
  recordedByName: string
  recordedAt: string
}

export const GENDER_LABELS: Record<Gender, string> = {
  MALE: 'Nam',
  FEMALE: 'Nữ',
  OTHER: 'Khác',
}

export const EVENT_TYPE_LABELS: Record<ResidenceEventType, string> = {
  MOVE_IN: 'Chuyển đến',
  MOVE_OUT: 'Chuyển đi / rời hộ',
  TRANSFER_HOUSEHOLD: 'Chuyển hộ',
  TRANSFER_APARTMENT: 'Chuyển căn hộ',
  UPDATE: 'Cập nhật hồ sơ',
  CHANGE_REPRESENTATIVE: 'Đổi chủ hộ',
  REGISTER_RESIDENCE: 'Đăng ký cư trú',
  END_REGISTRATION: 'Kết thúc đăng ký',
}

export const EVENT_TYPE_TONES: Record<ResidenceEventType, 'success' | 'neutral' | 'warning' | 'danger'> = {
  MOVE_IN: 'success',
  MOVE_OUT: 'danger',
  TRANSFER_HOUSEHOLD: 'warning',
  TRANSFER_APARTMENT: 'warning',
  UPDATE: 'neutral',
  CHANGE_REPRESENTATIVE: 'warning',
  REGISTER_RESIDENCE: 'success',
  END_REGISTRATION: 'neutral',
}

export function todayIsoVietnam(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
}
