import type { Resident } from '../residents/types'

export type HouseholdStatus = 'ACTIVE' | 'INACTIVE'

export type HouseholdApartmentSummary = {
  id: string
  code: string
  floor: number
  status: 'ACTIVE' | 'INACTIVE'
}

export type HouseholdRepresentativeSummary = {
  id: string
  fullName: string
  phone: string | null
  nationalId: string | null
}

export type Household = {
  id: string
  code: string
  status: HouseholdStatus
  moveInDate: string | null
  note: string | null
  apartment: HouseholdApartmentSummary | null
  representative: HouseholdRepresentativeSummary | null
  memberCount: number
  createdAt: string
  updatedAt: string
}

export type HouseholdDetail = Household & {
  members: Resident[]
}

export type HouseholdPage = {
  items: Household[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type ApartmentCandidate = {
  id: string
  code: string
  floor: number
  area: string
  owner: {
    id: string
    username: string
    fullName: string
    phone: string | null
    email: string | null
  } | null
}
