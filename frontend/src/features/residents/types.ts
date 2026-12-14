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
  residenceStatus: ResidenceStatus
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
  effectiveAt?: string | null
  reason: string
  beforeSnapshot: string | null
  afterSnapshot: string | null
  recordedById: string
  recordedByName: string
  recordedAt: string
}

export type ResidenceEventPage = {
  items: ResidenceEvent[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type RegistrationType = 'PERMANENT_RESIDENCE' | 'TEMPORARY_RESIDENCE' | 'TEMPORARY_ABSENCE'
export type ResidenceStatus = RegistrationType | 'MOVED_OUT'

export const RESIDENCE_STATUS_LABELS: Record<ResidenceStatus, string> = {
  PERMANENT_RESIDENCE: 'Thường trú',
  TEMPORARY_RESIDENCE: 'Tạm trú',
  TEMPORARY_ABSENCE: 'Tạm vắng',
  MOVED_OUT: 'Đã chuyển đi',
}

export const RESIDENCE_STATUS_TONES: Record<ResidenceStatus, 'success' | 'warning' | 'neutral'> = {
  PERMANENT_RESIDENCE: 'success',
  TEMPORARY_RESIDENCE: 'warning',
  TEMPORARY_ABSENCE: 'warning',
  MOVED_OUT: 'neutral',
}
export type RegistrationStatus = 'ACTIVE' | 'ENDED' | 'CANCELLED'
export type EffectiveRegistrationState = 'EFFECTIVE' | 'UPCOMING' | 'EXPIRED' | 'ENDED' | 'CANCELLED'

export type ResidenceRegistration = {
  id: string
  residentId: string
  residentName: string
  residentIdentityNumber: string | null
  householdId: string
  apartmentId: string
  apartmentCode: string
  registrationType: RegistrationType
  status: RegistrationStatus
  effectiveState: EffectiveRegistrationState
  startDate: string
  endDate: string | null
  addressOrDestination: string | null
  reason: string
  registeredById: string
  registeredByName: string
  endedById: string | null
  endedByName: string | null
  createdAt: string
  updatedAt: string
}

export type ResidenceRegistrationPage = {
  items: ResidenceRegistration[]
  page: number
  size: number
  totalElements: number
  totalPages: number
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

export const REGISTRATION_TYPE_LABELS: Record<RegistrationType, string> = {
  PERMANENT_RESIDENCE: 'Đăng ký thường trú',
  TEMPORARY_RESIDENCE: 'Đăng ký tạm trú',
  TEMPORARY_ABSENCE: 'Khai báo tạm vắng',
}

export const REGISTRATION_TYPE_TONES: Record<RegistrationType, 'success' | 'warning' | 'neutral'> = {
  PERMANENT_RESIDENCE: 'success',
  TEMPORARY_RESIDENCE: 'warning',
  TEMPORARY_ABSENCE: 'neutral',
}

export const EFFECTIVE_STATE_LABELS: Record<EffectiveRegistrationState, string> = {
  EFFECTIVE: 'Đang hiệu lực',
  UPCOMING: 'Sắp hiệu lực',
  EXPIRED: 'Đã hết hạn',
  ENDED: 'Đã kết thúc',
  CANCELLED: 'Đã hủy',
}

export const EFFECTIVE_STATE_TONES: Record<EffectiveRegistrationState, 'success' | 'warning' | 'danger' | 'neutral'> = {
  EFFECTIVE: 'success',
  UPCOMING: 'warning',
  EXPIRED: 'danger',
  ENDED: 'neutral',
  CANCELLED: 'neutral',
}

export function todayIsoVietnam(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
}
