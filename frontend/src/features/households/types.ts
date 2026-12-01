import type { Resident } from '../residents/types'

export type HouseholdApartmentSummary = {
  id: string
  code: string
  floor: number
  area: string
}

export type HouseholdAccountSummary = {
  id: string
  username: string
  fullName: string
  email: string | null
  active: boolean
}

export type HouseholdRepresentativeSummary = {
  id: string
  fullName: string
  phone: string | null
  identityNumber: string | null
}

export type Household = {
  id: string
  apartment: HouseholdApartmentSummary
  account: HouseholdAccountSummary | null
  moveInDate: string
  moveOutDate: string | null
  active: boolean
  memberCount: number
  note: string | null
  representative: HouseholdRepresentativeSummary | null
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
}

export function householdTitle(household: Pick<Household, 'id' | 'representative' | 'apartment'>): string {
  if (household.representative?.fullName) return `Hộ ${household.representative.fullName}`
  if (household.apartment?.code) return `Hộ căn ${household.apartment.code}`
  return `Hộ #${household.id}`
}
