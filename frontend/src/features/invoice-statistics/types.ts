export type InvoiceTotals = {
  totalAmount: string; paidAmount: string; unpaidAmount: string; overdueAmount: string
  invoiceCount: number; paidCount: number; unpaidCount: number; overdueCount: number; collectionRate: string
}
export type InvoicePeriodStatistics = { feePeriodId: string; name: string; year: number; month: number; dueDate: string | null; totals: InvoiceTotals }
export type InvoiceStatistics = { asOfDate: string; totals: InvoiceTotals; periods: InvoicePeriodStatistics[] }
