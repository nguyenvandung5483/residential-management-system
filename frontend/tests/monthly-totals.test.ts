import test from 'node:test'
import assert from 'node:assert/strict'
import { monthlyTotals } from '../src/features/dashboard/monthlyTotals.ts'
import type { InvoicePeriodStatistics, InvoiceTotals } from '../src/features/invoice-statistics/types.ts'

const totals: InvoiceTotals = { totalAmount: '300', paidAmount: '100', unpaidAmount: '200', overdueAmount: '50', invoiceCount: 3, paidCount: 1, unpaidCount: 2, overdueCount: 1, collectionRate: '33.33' }
const period = (year: number, month: number, values = totals): InvoicePeriodStatistics => ({ feePeriodId: '1', name: 'Đợt thu', year, month, dueDate: null, totals: values })
test('uses server Vietnam month and sums matching periods only', () => {
  const result = monthlyTotals({ asOfDate: '2026-12-01', totals, periods: [period(2026, 12), period(2026, 12), period(2026, 11), period(2025, 12)] })
  assert.deepEqual(result, { totalAmount: '600', paidAmount: '200', unpaidAmount: '400', overdueAmount: '100', invoiceCount: 6, paidCount: 2, unpaidCount: 4, overdueCount: 2, collectionRate: '33.33' })
})
test('no matching periods returns zeros', () => {
  const result = monthlyTotals({ asOfDate: '2027-01-01', totals, periods: [period(2026, 12)] })
  assert.equal(result.totalAmount, '0')
  assert.equal(result.invoiceCount, 0)
  assert.equal(result.collectionRate, '0.00')
})
test('large amounts retain precision', () => {
  const large = { ...totals, totalAmount: '999999999999999999', paidAmount: '999999999999999999', unpaidAmount: '0', overdueAmount: '0' }
  const result = monthlyTotals({ asOfDate: '2026-12-07', totals, periods: [period(2026, 12, large), period(2026, 12, large)] })
  assert.equal(result.totalAmount, '1999999999999999998')
  assert.equal(result.collectionRate, '100.00')
})
