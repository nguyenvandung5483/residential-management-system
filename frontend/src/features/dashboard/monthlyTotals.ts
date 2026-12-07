import type { InvoiceStatistics, InvoiceTotals } from '../invoice-statistics/types.ts'

export function monthlyTotals(data: InvoiceStatistics): InvoiceTotals {
  const [year, month] = data.asOfDate.split('-').map(Number)
  const periods = data.periods.filter(period => period.year === year && period.month === month)
  const sum = (key: 'totalAmount' | 'paidAmount' | 'unpaidAmount' | 'overdueAmount') => periods.reduce((total, period) => total + BigInt(period.totals[key]), 0n)
  const count = (key: 'invoiceCount' | 'paidCount' | 'unpaidCount' | 'overdueCount') => periods.reduce((total, period) => total + period.totals[key], 0)
  const total = sum('totalAmount'), paid = sum('paidAmount')
  const rate = total === 0n ? 0n : (paid * 10000n + total / 2n) / total
  return {
    totalAmount: total.toString(), paidAmount: paid.toString(), unpaidAmount: sum('unpaidAmount').toString(), overdueAmount: sum('overdueAmount').toString(),
    invoiceCount: count('invoiceCount'), paidCount: count('paidCount'), unpaidCount: count('unpaidCount'), overdueCount: count('overdueCount'),
    collectionRate: `${rate / 100n}.${(rate % 100n).toString().padStart(2, '0')}`,
  }
}
