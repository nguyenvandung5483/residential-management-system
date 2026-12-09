import type { InvoicePeriodStatistics, InvoiceTotals } from './types'

export function summarizePeriods(periods: InvoicePeriodStatistics[]): InvoiceTotals {
  const money = (key: 'totalAmount' | 'paidAmount' | 'unpaidAmount' | 'overdueAmount') =>
    periods.reduce((sum, period) => sum + BigInt(period.totals[key].split('.')[0]), 0n)
  const count = (key: 'invoiceCount' | 'paidCount' | 'unpaidCount' | 'overdueCount') =>
    periods.reduce((sum, period) => sum + period.totals[key], 0)
  const total = money('totalAmount'), paid = money('paidAmount')
  return {
    totalAmount: String(total), paidAmount: String(paid),
    unpaidAmount: String(money('unpaidAmount') - money('overdueAmount')), overdueAmount: String(money('overdueAmount')),
    invoiceCount: count('invoiceCount'), paidCount: count('paidCount'),
    unpaidCount: count('unpaidCount') - count('overdueCount'), overdueCount: count('overdueCount'),
    collectionRate: total ? (Number(paid * 10000n / total) / 100).toFixed(2) : '0.00',
  }
}
