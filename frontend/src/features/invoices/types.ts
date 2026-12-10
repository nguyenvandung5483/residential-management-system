export type InvoiceItem = {
  id: string; feeTypeId: string; feeNameSnapshot: string; unitSnapshot: string
  areaSnapshot: string; unitPriceSnapshot: string; amount: string
  calculationMethodSnapshot?: 'BY_AREA' | 'BY_VEHICLE'; quantitySnapshot?: string
}
export type Invoice = {
  id: string; invoiceNo: string; feePeriodId: string; feePeriodName: string
  apartmentId: string; householdId: string; responsibleUserId: string
  apartmentCodeSnapshot: string; apartmentAreaSnapshot: string; payerNameSnapshot: string
  totalAmount: string; status: 'UNPAID' | 'PAID'; dueDate: string | null; overdue: boolean
  issuedBy: string; issuedAt: string; items: InvoiceItem[]
}
export type InvoicePage = { items: Invoice[]; page: number; size: number; totalElements: number; totalPages: number }
