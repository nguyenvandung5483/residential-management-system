import { api } from '../../lib/api';
import type { UtilityTierBreakdown } from '../utility/types';

export type InvoiceStatus = 'UNPAID' | 'PAID' | 'OVERDUE';

export interface InvoiceItemDto {
  id: number;
  feeTypeId: number;
  feeName: string;
  calculationMethod: string;
  unitPrice: number;
  quantity: number;
  amount: number;
  vehiclesSnapshot?: { vehicleId: number; registrationId: number; licensePlate: string; vehicleType: 'MOTORBIKE' | 'CAR'; startDate: string; endDate: string | null }[];
  tierBreakdown?: UtilityTierBreakdown | null;
}

export interface InvoiceDto {
  id: number;
  feePeriodId: number;
  feePeriodName: string;
  billingMonth: number;
  billingYear: number;
  householdId: number;
  apartmentId: number;
  apartmentCode: string;
  recipientName: string;
  recipientEmail: string;
  paymentCode: string;
  totalAmount: number;
  paidAmount: number;
  status: InvoiceStatus;
  dueDate: string;
  issuedAt: string;
  paidAt: string | null;
  items: InvoiceItemDto[];
}

export interface PaymentQrDto {
  invoiceId: number;
  paymentCode: string;
  amount: number;
  status: InvoiceStatus;
  bankId: string;
  accountNo: string;
  accountName: string;
  qrImageUrl: string;
}

export interface IssueInvoicesResponse {
  feePeriodId: number;
  createdCount: number;
  skippedCount: number;
  emailsQueued: number;
}

export interface NotificationLogDto {
  id: number;
  invoiceId: number | null;
  recipientEmail: string;
  notificationType: 'INVOICE_ISSUED' | 'PAYMENT_REMINDER' | 'PAYMENT_SUCCESS' | 'DONATION_CAMPAIGN';
  subject: string;
  status: 'SENT' | 'FAILED' | 'SKIPPED';
  errorMessage: string | null;
  sentAt: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

async function getCsrfHeaders(): Promise<Record<string, string>> {
  const csrf = await api<{ headerName: string; token: string }>('/auth/csrf');
  return { [csrf.headerName]: csrf.token };
}

export const billingApi = {
  listInvoices(params: { periodId?: number; status?: InvoiceStatus | ''; q?: string; page?: number; size?: number }) {
    const query = new URLSearchParams();
    if (params.periodId) query.set('periodId', String(params.periodId));
    if (params.status) query.set('status', params.status);
    if (params.q) query.set('q', params.q);
    query.set('page', String(params.page ?? 0));
    query.set('size', String(params.size ?? 20));
    return api<PageResponse<InvoiceDto>>(`/billing/invoices?${query.toString()}`);
  },

  listMyInvoices() {
    return api<InvoiceDto[]>('/billing/invoices/my');
  },

  getInvoice(id: number) {
    return api<InvoiceDto>(`/billing/invoices/${id}`);
  },

  getPaymentQr(id: number) {
    return api<PaymentQrDto>(`/billing/invoices/${id}/qr`);
  },

  async issueInvoices(periodId: number) {
    const headers = await getCsrfHeaders();
    return api<IssueInvoicesResponse>(`/fee-periods/${periodId}/issue-invoices`, {
      method: 'POST',
      headers,
    });
  },

  async confirmPayment(id: number, method: 'BANK_QR' | 'CASH' = 'BANK_QR') {
    const headers = await getCsrfHeaders();
    return api<InvoiceDto>(`/billing/invoices/${id}/confirm-payment`, {
      method: 'POST',
      headers,
      body: JSON.stringify({ method }),
    });
  },

  async sendReminder(id: number) {
    const headers = await getCsrfHeaders();
    return api<void>(`/billing/invoices/${id}/remind`, {
      method: 'POST',
      headers,
    });
  },

  listNotifications() {
    return api<NotificationLogDto[]>('/notifications');
  },
};
