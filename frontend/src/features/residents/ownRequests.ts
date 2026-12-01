import type { Gender } from './types'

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

export type OwnRequest = {
  id: string
  residentId: string | null
  residentName: string
  requestType: 'ADD_RESIDENT' | 'UPDATE_RESIDENT'
  data: string | MemberDetails | AdditionData
  reason: string
  status: RequestStatus
  reviewNote: string | null
  createdAt: string
  reviewedAt: string | null
}

export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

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

export function requestPayload(request: OwnRequest): { details: MemberDetails; addition: AdditionData | null } {
  const payload = typeof request.data === 'string'
    ? JSON.parse(request.data) as (LegacyDetails | (Omit<AdditionData, 'data'> & { data: LegacyDetails }))
    : request.data
  if ('data' in payload && payload.data) {
    const details = normalizeDetails(payload.data)
    return {
      details,
      addition: {
        data: details,
        phone: payload.phone ?? null,
        startDate: payload.startDate || '',
        note: payload.note ?? null,
        reason: payload.reason || '',
      },
    }
  }
  return { details: normalizeDetails(payload as LegacyDetails), addition: null }
}
