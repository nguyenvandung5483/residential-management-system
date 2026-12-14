import type { Gender, RegistrationType } from './types'

export type RequestType =
  | 'REGISTER_VEHICLE'
  | 'STOP_VEHICLE'
  | 'ADD_RESIDENT'
  | 'UPDATE_RESIDENT'
  | 'REMOVE_RESIDENT'
  | 'CHANGE_REPRESENTATIVE'
  | 'MOVE_OUT_HOUSEHOLD'
  | 'PERMANENT_RESIDENCE'
  | 'TEMPORARY_RESIDENCE'
  | 'TEMPORARY_ABSENCE'

export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

export type MemberDetails = {
  fullName: string
  birthDate: string | null
  gender: Gender | null
  relationship: string
  identityNumber: string | null
}

export type AdditionData = {
  data: MemberDetails
  phone: string | null
  startDate: string
  note: string | null
  reason: string
}

export type RemoveMemberData = {
  residentId: string | number
  residentName?: string
  effectiveDate: string
  reason?: string
}

export type ChangeRepresentativeRequestData = {
  residentId: string | number
  candidateName?: string
  previousHeadMoveOut: boolean
  previousHeadRelationship: string | null
  effectiveDate: string
  reason?: string
}

export type MoveOutHouseholdRequestData = {
  moveOutDate: string
  reason?: string
}

export type TemporaryResidentGuestInput = {
  fullName: string
  birthDate: string | null
  gender: Gender | null
  relationship: string
  phone: string | null
  identityNumber: string | null
  note: string | null
}

export type RegistrationRequestData = {
  registrationType: RegistrationType
  residentId: string | number | null
  residentName?: string | null
  newResident?: TemporaryResidentGuestInput | null
  startDate: string
  endDate: string | null
  addressOrDestination: string | null
  reason?: string
}

export type OwnRequest = {
  id: string
  householdId?: string
  apartmentCode?: string
  residentId: string | null
  residentName: string
  headName?: string
  requestType: RequestType
  data: string | Record<string, unknown>
  beforeSnapshot?: string | Record<string, unknown> | null
  reason: string
  status: RequestStatus
  reviewNote: string | null
  requestedByName?: string | null
  reviewedByName?: string | null
  createdAt: string
  reviewedAt: string | null
}

export type OwnRequestsPage = {
  items: OwnRequest[]
  statistics: Record<RequestStatus, number>
  totalElements: number
  totalPages: number
  page: number
  size: number
}

export const REQUEST_LABELS: Record<RequestStatus, string> = {
  PENDING: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
  CANCELLED: 'Đã hủy',
}

export const REQUEST_TONES = {
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  CANCELLED: 'neutral',
} as const

export const REQUEST_TYPE_LABELS: Record<RequestType, string> = {
  REGISTER_VEHICLE: 'Đăng ký gửi xe',
  STOP_VEHICLE: 'Ngừng gửi xe',
  ADD_RESIDENT: 'Thêm thành viên',
  UPDATE_RESIDENT: 'Cập nhật nhân khẩu',
  REMOVE_RESIDENT: 'Báo rời hộ',
  CHANGE_REPRESENTATIVE: 'Đổi chủ hộ',
  MOVE_OUT_HOUSEHOLD: 'Cả hộ chuyển đi',
  PERMANENT_RESIDENCE: 'Đăng ký thường trú',
  TEMPORARY_RESIDENCE: 'Đăng ký tạm trú',
  TEMPORARY_ABSENCE: 'Khai báo tạm vắng',
}

export const REQUEST_TYPE_TONES: Record<RequestType, 'success' | 'warning' | 'danger' | 'neutral'> = {
  REGISTER_VEHICLE: 'success',
  STOP_VEHICLE: 'warning',
  ADD_RESIDENT: 'success',
  UPDATE_RESIDENT: 'neutral',
  REMOVE_RESIDENT: 'warning',
  CHANGE_REPRESENTATIVE: 'warning',
  MOVE_OUT_HOUSEHOLD: 'danger',
  PERMANENT_RESIDENCE: 'success',
  TEMPORARY_RESIDENCE: 'warning',
  TEMPORARY_ABSENCE: 'neutral',
}

type LegacyDetails = Partial<MemberDetails> & {
  dateOfBirth?: string | null
  nationalId?: string | null
}

function normalizeDetails(raw: LegacyDetails): MemberDetails {
  return {
    fullName: raw.fullName || '',
    birthDate: raw.birthDate ?? raw.dateOfBirth ?? null,
    gender: raw.gender ?? null,
    relationship: raw.relationship || '',
    identityNumber: raw.identityNumber ?? raw.nationalId ?? null,
  }
}

export function parseJsonObject<T = Record<string, unknown>>(raw: unknown): T | null {
  if (!raw) return null
  if (typeof raw === 'object') return raw as T
  if (typeof raw !== 'string') return null
  try {
    const parsed = JSON.parse(raw) as unknown
    return parsed && typeof parsed === 'object' ? (parsed as T) : null
  } catch {
    return null
  }
}

export function parseBeforeDetails(raw: unknown): MemberDetails | null {
  const parsed = parseJsonObject<LegacyDetails>(raw)
  if (!parsed || !('fullName' in parsed)) return null
  return normalizeDetails(parsed)
}

export type ParsedRequestPayload = {
  vehicle?: { licensePlate: string; vehicleType: string; startDate: string; endDate: string }
  kind: RequestType
  details: MemberDetails | null
  beforeDetails: MemberDetails | null
  addition: AdditionData | null
  removeMember: RemoveMemberData | null
  changeRepresentative: ChangeRepresentativeRequestData | null
  moveOutHousehold: MoveOutHouseholdRequestData | null
  registration: RegistrationRequestData | null
}

export function parseRequestPayload(request: OwnRequest): ParsedRequestPayload {
  const payload = parseJsonObject<Record<string, unknown>>(request.data) || {}
  const beforeDetails = parseBeforeDetails(request.beforeSnapshot)
  if (request.requestType === 'REGISTER_VEHICLE' || request.requestType === 'STOP_VEHICLE') {
    const before = parseJsonObject<Record<string, unknown>>(request.beforeSnapshot) || {}
    return {
      kind: request.requestType, details: null, beforeDetails: null, addition: null,
      removeMember: null, changeRepresentative: null, moveOutHousehold: null, registration: null,
      vehicle: {
        licensePlate: String(payload.licensePlate || before.licensePlate || ''),
        vehicleType: String(payload.vehicleType || before.vehicleType || ''),
        startDate: String(payload.startDate || before.startDate || ''),
        endDate: String(payload.endDate || ''),
      },
    }
  }
  if (request.requestType === 'ADD_RESIDENT' && 'data' in payload && payload.data && typeof payload.data === 'object') {
    const details = normalizeDetails(payload.data as LegacyDetails)
    return {
      kind: 'ADD_RESIDENT',
      details,
      beforeDetails: null,
      addition: {
        data: details,
        phone: (payload.phone as string | null | undefined) ?? null,
        startDate: String(payload.startDate || ''),
        note: (payload.note as string | null | undefined) ?? null,
        reason: String(payload.reason || request.reason || ''),
      },
      removeMember: null,
      changeRepresentative: null,
      moveOutHousehold: null,
      registration: null,
    }
  }
  if (request.requestType === 'REMOVE_RESIDENT') {
    return {
      kind: 'REMOVE_RESIDENT',
      details: beforeDetails,
      beforeDetails,
      addition: null,
      removeMember: payload as unknown as RemoveMemberData,
      changeRepresentative: null,
      moveOutHousehold: null,
      registration: null,
    }
  }
  if (request.requestType === 'CHANGE_REPRESENTATIVE') {
    return {
      kind: 'CHANGE_REPRESENTATIVE',
      details: null,
      beforeDetails,
      addition: null,
      removeMember: null,
      changeRepresentative: payload as unknown as ChangeRepresentativeRequestData,
      moveOutHousehold: null,
      registration: null,
    }
  }
  if (request.requestType === 'MOVE_OUT_HOUSEHOLD') {
    return {
      kind: 'MOVE_OUT_HOUSEHOLD',
      details: null,
      beforeDetails: null,
      addition: null,
      removeMember: null,
      changeRepresentative: null,
      moveOutHousehold: payload as unknown as MoveOutHouseholdRequestData,
      registration: null,
    }
  }
  if (
    request.requestType === 'PERMANENT_RESIDENCE'
    || request.requestType === 'TEMPORARY_RESIDENCE'
    || request.requestType === 'TEMPORARY_ABSENCE'
  ) {
    return {
      kind: request.requestType,
      details: beforeDetails,
      beforeDetails,
      addition: null,
      removeMember: null,
      changeRepresentative: null,
      moveOutHousehold: null,
      registration: payload as unknown as RegistrationRequestData,
    }
  }
  return {
    kind: 'UPDATE_RESIDENT',
    details: normalizeDetails(payload as LegacyDetails),
    beforeDetails,
    addition: null,
    removeMember: null,
    changeRepresentative: null,
    moveOutHousehold: null,
    registration: null,
  }
}

export function requestPayload(request: OwnRequest): { details: MemberDetails; addition: AdditionData | null } {
  const parsed = parseRequestPayload(request)
  return {
    details: parsed.details || { fullName: request.residentName || '', birthDate: null, gender: null, relationship: '', identityNumber: null },
    addition: parsed.addition,
  }
}
