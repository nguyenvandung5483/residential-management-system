export type Apartment = {
  owner: OwnerAccount | null
  id: string; code: string; floor: number; area: string; status: 'ACTIVE' | 'INACTIVE'
  payerName: string | null; payerPhone: string | null; payerAddress: string | null; billingReady: boolean
  createdAt: string; updatedAt: string
}
export type OwnerAccount = { id: string; username: string; fullName: string; phone: string | null; active: boolean }
export type ApartmentPage = { items: Apartment[]; page: number; size: number; totalElements: number; totalPages: number }
