export type ManagedUser = {
  id: string; username: string; fullName: string; email: string | null; phone: string | null
  role: 'ADMIN' | 'STAFF' | 'RESIDENT'; active: boolean; createdAt: string; updatedAt: string; residing: boolean
}
export type UserPage = { items: ManagedUser[]; page: number; size: number; totalElements: number; totalPages: number }
export type ManagementRole = 'ADMIN' | 'STAFF'
export const ROLE_LABELS = { ADMIN: 'Quản trị viên', STAFF: 'Nhân viên', RESIDENT: 'Cư dân' } as const
