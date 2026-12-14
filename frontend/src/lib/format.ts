const number = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })
const timestamp = new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
type Decimal = number | string | null | undefined

function numeric(value: Decimal): number | null {
  if (value == null || typeof value === 'string' && !/^[+-]?\d+(?:\.\d+)?$/.test(value)) return null
  const result = Number(value)
  return Number.isFinite(result) ? result : null
}

export function formatMoney(value: Decimal): string {
  if (typeof value === 'number') return Number.isSafeInteger(value) ? money.format(value) : '—'
  if (typeof value !== 'string' || !/^[+-]?\d+(?:\.0+)?$/.test(value)) return '—'
  return money.format(BigInt(value.split('.')[0]))
}

export function formatArea(value: Decimal): string {
  const parsed = numeric(value)
  return parsed == null ? '—' : `${number.format(parsed)} m²`
}

export function formatDate(value: string | null | undefined): string {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return '—'
  const date = new Date(`${value}T00:00:00Z`)
  if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value) return '—'
  return value.split('-').reverse().join('/')
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/.test(value)) return '—'
  const date = new Date(value)
  const [hour, minute, second] = value.slice(11, 19).split(':').map(Number)
  if (formatDate(value.slice(0, 10)) === '—' || hour > 23 || minute > 59 || second > 59) return '—'
  return Number.isFinite(date.getTime()) ? timestamp.format(date) : '—'
}

export function maskIdentityNumber(value: string | null | undefined): string {
  if (!value) return '—'
  const clean = value.trim()
  if (clean.length <= 4) return clean
  return `${'•'.repeat(clean.length - 4)}${clean.slice(-4)}`
}
