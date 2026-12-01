import type { Resident } from '../residents/types'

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
  id: string
  code: string
  floor: number
  area: string
  occupied: boolean
  occupancyStatus: 'VACANT' | 'OCCUPIED'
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
