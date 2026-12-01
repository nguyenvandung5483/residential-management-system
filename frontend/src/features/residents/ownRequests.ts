import type { Gender, ResidentStatus } from './types'
export type MemberDetails = { fullName: string; dateOfBirth: string | null; gender: Gender | null; relationship: string; nationalId: string | null; status: ResidentStatus }
export type AdditionData = { data: MemberDetails; phone: string | null; startDate: string; note: string | null; reason: string }
export type OwnRequest = { id: string; residentId: string | null; residentName: string; requestType: 'ADD_RESIDENT' | 'UPDATE_RESIDENT'; data: string | MemberDetails | AdditionData; reason: string; status: RequestStatus; reviewNote: string | null; createdAt: string; reviewedAt: string | null }
export type RequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
export type OwnRequestsPage = { items: OwnRequest[]; statistics: Record<RequestStatus, number>; totalElements: number; totalPages: number; page: number; size: number }
export const REQUEST_LABELS: Record<RequestStatus, string> = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối', CANCELLED: 'Đã hủy' }
export const REQUEST_TONES = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', CANCELLED: 'neutral' } as const
export function requestPayload(request: OwnRequest): { details: MemberDetails; addition: AdditionData | null } {
  const payload = typeof request.data === 'string' ? JSON.parse(request.data) as MemberDetails | AdditionData : request.data
  return 'data' in payload ? { details: payload.data, addition: payload } : { details: payload, addition: null }
}
