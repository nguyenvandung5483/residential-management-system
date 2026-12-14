import type { InvoiceDto } from '../billing/billingApi'

export function residentToday() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
}

export function isResidentInvoiceOverdue(invoice: Pick<InvoiceDto, 'status' | 'dueDate'>, today = residentToday()): boolean {
  return invoice.status !== 'PAID' && (invoice.status === 'OVERDUE' || Boolean(invoice.dueDate && invoice.dueDate.slice(0, 10) < today))
}

export function pendingResidentInvoices(invoices: InvoiceDto[], today = residentToday()): InvoiceDto[] {
  return invoices.filter(invoice => invoice.status !== 'PAID')
    .sort((a, b) => Number(isResidentInvoiceOverdue(b, today)) - Number(isResidentInvoiceOverdue(a, today))
      || (a.dueDate || '9999').localeCompare(b.dueDate || '9999') || a.issuedAt.localeCompare(b.issuedAt))
    .slice(0, 3)
}
