export type ManagedUser = {
  id: string; username: string; fullName: string; email: string | null; phone: string | null
  role: 'ADMIN' | 'STAFF' | 'OWNER' | 'RESIDENT'; active: boolean; createdAt: string; updatedAt: string
}
export type UserPage = { items: ManagedUser[]; page: number; size: number; totalElements: number; totalPages: number }
