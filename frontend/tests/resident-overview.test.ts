import test from 'node:test'
import assert from 'node:assert/strict'
import { isResidentInvoiceOverdue, pendingResidentInvoices } from '../src/features/dashboard/residentOverview.ts'
import type { InvoiceDto } from '../src/features/billing/billingApi.ts'

function invoice(id: number, status: InvoiceDto['status'], dueDate: string): InvoiceDto {
  return { id, status, dueDate, feePeriodId: id, feePeriodName: 'Tháng 12/2026', billingMonth: 12, billingYear: 2026,
    householdId: 1, apartmentId: 1, apartmentCode: '101', recipientName: 'Cư dân', recipientEmail: '', paymentCode: `HD${id}`,
    totalAmount: 100000, paidAmount: status === 'PAID' ? 100000 : 0, issuedAt: '2026-12-01T00:00:00Z', paidAt: null, items: [] }
}

test('overdue status respects the deadline and never marks a paid invoice overdue', () => {
  assert.equal(isResidentInvoiceOverdue(invoice(1, 'UNPAID', '2026-12-08'), '2026-12-09'), true)
  assert.equal(isResidentInvoiceOverdue(invoice(1, 'UNPAID', '2026-12-09'), '2026-12-09'), false)
  assert.equal(isResidentInvoiceOverdue(invoice(1, 'PAID', '2026-12-01'), '2026-12-09'), false)
  assert.equal(isResidentInvoiceOverdue(invoice(1, 'OVERDUE', ''), '2026-12-09'), true)
})

test('dashboard previews three pending invoices, overdue first, without changing the original list', () => {
  const rows = [invoice(1, 'PAID', '2026-11-01'), invoice(2, 'UNPAID', '2026-12-20'), invoice(3, 'UNPAID', '2026-12-05'), invoice(4, 'UNPAID', '2026-12-03'), invoice(5, 'UNPAID', '2026-12-30')]
  assert.deepEqual(pendingResidentInvoices(rows, '2026-12-09').map(row => row.id), [4, 3, 2])
  assert.deepEqual(rows.map(row => row.id), [1, 2, 3, 4, 5])
  assert.deepEqual(pendingResidentInvoices([], '2026-12-09'), [])
  assert.deepEqual(pendingResidentInvoices([invoice(1, 'PAID', '2026-11-01')], '2026-12-09'), [])
})
