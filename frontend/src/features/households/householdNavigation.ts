export function householdReturnTo(value: string | null): string | null {
  return value && /^\/households\/\d+\?tab=(members|vehicles|residency|invoices|contributions|history)$/.test(value) ? value : null
}

export function householdAction(path: string, householdId: string, tab: string, values: Record<string, string> = {}) {
  return `${path}?${new URLSearchParams({ householdId, returnTo: `/households/${householdId}?tab=${tab}`, ...values })}`
}
