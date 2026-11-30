export type Gender = 'MALE' | 'FEMALE' | 'OTHER'
export type ResidentStatus = 'RESIDING' | 'TEMPORARY_RESIDENT' | 'TEMPORARY_ABSENT' | 'MOVED_OUT'

export type Resident = {
  id: string
  householdId: string | null
  householdCode: string | null
  apartmentId: string | null
  apartmentCode: string | null
  representative: boolean
  fullName: string
  dateOfBirth: string | null
  gender: Gender | null
  relationship: string
  phone: string | null
  nationalId: string | null
  email: string | null
  status: ResidentStatus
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

export const GENDER_LABELS: Record<Gender, string> = {
  MALE: 'Nam',
  FEMALE: 'Nữ',
  OTHER: 'Khác',
}

export const RESIDENT_STATUS_LABELS: Record<ResidentStatus, string> = {
  RESIDING: 'Thường trú',
  TEMPORARY_RESIDENT: 'Tạm trú',
  TEMPORARY_ABSENT: 'Tạm vắng',
  MOVED_OUT: 'Đã chuyển đi',
}

export const RESIDENT_STATUS_TONES: Record<ResidentStatus, 'success' | 'neutral' | 'warning' | 'danger'> = {
  RESIDING: 'success',
  TEMPORARY_RESIDENT: 'neutral',
  TEMPORARY_ABSENT: 'warning',
  MOVED_OUT: 'danger',
}
