import type { RegistrationType, ResidenceRegistration } from '../residents/types'

export const RESIDENT_REQUESTS_UPDATED = 'resident:requests-updated'

export function memberRegistrationTypes(memberId: string, registrations: ResidenceRegistration[]): RegistrationType[] {
  const effective = new Set(registrations.filter(item => item.residentId === memberId && item.effectiveState === 'EFFECTIVE').map(item => item.registrationType))
  return (['PERMANENT_RESIDENCE', 'TEMPORARY_RESIDENCE', 'TEMPORARY_ABSENCE'] as const).filter(type => effective.has(type))
}
