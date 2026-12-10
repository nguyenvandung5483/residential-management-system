import type { IconName } from '../../components/ui/AppIcon'
import type { InvoiceDto } from './billingApi'

export type NotificationKind = 'INVOICE' | 'SYSTEM' | 'NEWS' | 'REQUEST'
export type NotificationTone = 'invoice' | 'success' | 'maintenance' | 'donation' | 'system' | 'news' | 'request'
export type NotificationDetailData = {
  paymentCode?: string
  apartmentCode?: string
  paymentStatus?: string
  dueDate?: string
  totalAmount?: string
  feeLines?: { name: string; amount: string }[]
  description?: string
  reference?: string
  processedAt?: string
}

export type SystemNotification = {
  id: string
  title: string
  kind: NotificationKind
  tone: NotificationTone
  icon: IconName
  statusLabel: string
  statusTone: NotificationTone
  createdAt: string
  defaultUnread: boolean
  needsAction: boolean
  primaryDetail?: string
  secondaryDetail: string
  searchText: string
  to: string
  isInvoice: boolean
  invoiceId?: number | null
  invoice?: InvoiceDto
  details?: NotificationDetailData
}
