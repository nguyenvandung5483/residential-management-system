import type { Resident } from '../residents/types'

export type OwnerAccount = {
  id: string
  username: string
  fullName: string
  phone: string | null
  active: boolean
}

export type ApartmentHouseholdSummary = {
  id: string
  code: string
  status: 'ACTIVE' | 'INACTIVE'
  moveInDate: string | null
  memberCount: number
  representative: {
    id: string
    fullName: string
    phone: string | null
    nationalId: string | null
  } | null
}

export type ApartmentHouseholdDetail = ApartmentHouseholdSummary & {
  note: string | null
  members: Resident[]
}

export type Apartment = {
  owner: OwnerAccount | null
  id: string
  code: string
  floor: number
  area: string
  status: 'ACTIVE' | 'INACTIVE'
  payerName: string | null
  payerPhone: string | null
  payerAddress: string | null
  billingReady: boolean
  occupied: boolean
  household: ApartmentHouseholdSummary | null
  createdAt: string
  updatedAt: string
}

export type ApartmentDetail = Omit<Apartment, 'household'> & {
  household: ApartmentHouseholdDetail | null
}

export type ApartmentPage = {
  items: Apartment[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
