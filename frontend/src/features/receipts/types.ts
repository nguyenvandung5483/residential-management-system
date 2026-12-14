export type ReceiptType = 'INVOICE' | 'DONATION'
export type PaymentMethod = 'CASH' | 'QR'

export type ReceiptItemSnapshot = {
  name: string
  unit: string | null
  quantity: string | null
  unitPrice: number | null
  amount: number
}

export type Receipt = {
  id: string
  receiptCode: string
  receiptType: ReceiptType
  paymentMethod: PaymentMethod
  invoiceId: string | null
  donationCampaignId: string | null
  householdId: string
  apartmentId: string
  apartmentCode: string
  payerUserId: string | null
  payerName: string
  title: string
  items: ReceiptItemSnapshot[]
  amount: number
  confirmedById: string | null
  confirmedByName: string | null
  paymentChannel: string | null
  paidAt: string
  note: string | null
  createdAt: string
}

export type ReceiptPage = {
  items: Receipt[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export const RECEIPT_TYPE_LABELS: Record<ReceiptType, string> = {
  INVOICE: 'Phiếu thu hóa đơn',
  DONATION: 'Phiếu đóng góp',
}

export const RECEIPT_TYPE_TONES: Record<ReceiptType, 'success' | 'neutral'> = {
  INVOICE: 'neutral',
  DONATION: 'success',
}

export const PAYMENT_METHOD_LABELS: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  QR: 'Chuyển khoản QR',
}

export const PAYMENT_METHOD_TONES: Record<PaymentMethod, 'success' | 'warning'> = {
  CASH: 'success',
  QR: 'warning',
}

export function paymentChannelLabel(channel: string | null | undefined, method: PaymentMethod): string {
  if (!channel) return method === 'CASH' ? 'Thu tiền mặt tại quầy' : 'Chuyển khoản QR'
  switch (channel.toUpperCase()) {
    case 'CASH_COUNTER':
      return 'Thu tiền mặt tại quầy'
    case 'QR_BANK_TRANSFER':
      return 'Chuyển khoản QR tự động'
    case 'QR_SANDBOX':
    case 'MOCK_QR':
      return 'Chuyển khoản QR (Mô phỏng)'
    case 'SEPAY_QR':
      return 'Chuyển khoản QR (SePay)'
    default:
      return channel
  }
}
