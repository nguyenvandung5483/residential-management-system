import { Badge } from '../../../components/ui/Badge'
import type { Invoice } from '../types'

export function InvoiceStatus({ invoice }: { invoice: Pick<Invoice, 'status' | 'overdue'> }) {
  if (invoice.status === 'PAID') return <Badge tone="success">Đã thanh toán</Badge>
  if (invoice.overdue) return <Badge tone="danger">Quá hạn</Badge>
  return <Badge tone="warning">Chưa thanh toán</Badge>
}
