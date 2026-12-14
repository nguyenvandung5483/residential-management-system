// Keep financial values as decimal strings; never round or pass through Number.
export function normalizeUnitPrice(value: string): string | null {
  const text = value.trim()
  if (!/^\d+(?:[.,]\d{1,2})?$/.test(text)) return null
  const [whole, fraction = ''] = text.replace(',', '.').split('.')
  const integer = whole.replace(/^0+(?=\d)/, '')
  if (integer.length > 13) return null
  const cents = fraction.padEnd(2, '0')
  if (BigInt(integer + cents) === 0n) return null
  return `${integer}.${cents}`
}

export function formatUnitPrice(value: string): string {
  if (!/^\d+\.\d{2}$/.test(value)) return '—'
  const [integer, fraction] = value.split('.')
  return `${integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${fraction}`
}

export function formatRate(value: string): string { return formatUnitPrice(value).replace(/,00$/, '') }
export function parseVietnamesePrice(value: string): string | null {
  if (!/^(?:\d{1,3}(?:\.\d{3})+|\d+)(?:,\d{1,2})?$/.test(value.trim())) return null
  return normalizeUnitPrice(value.trim().replaceAll('.', '').replace(',', '.'))
}
