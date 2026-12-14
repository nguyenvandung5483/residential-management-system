import { api } from '../../lib/api'
import { billingApi } from './billingApi'
import { loadAnnouncements } from '../dashboard/communityArticles'
import { REQUEST_LABELS, REQUEST_TYPE_LABELS } from '../residents/ownRequests'
import type { OwnRequest, OwnRequestsPage } from '../residents/ownRequests'
import type { AuthRole } from '../auth/hooks/AuthProvider'

export type NotificationCategory = 'INVOICE' | 'REQUEST' | 'NEWS' | 'DONATION' | 'SYSTEM'
export type InboxItem = {
  id: string; category: NotificationCategory; title: string; description: string; createdAt: string
  href: string; tone: 'primary' | 'success' | 'warning' | 'danger' | 'purple' | 'neutral'
  status?: string; amount?: number; dueDate?: string; dateOnly?: boolean; detail?: string
}
type Campaign = { id: string | number; code: string; name: string; purpose: string; startsOn: string; endsOn: string; createdAt?: string }
type User = { id: number; role: AuthRole }

export function notificationDay(value: string) {
  const date = new Date(value)
  return Number.isFinite(date.getTime()) ? new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(date) : ''
}

async function requestNotifications(resident: boolean): Promise<InboxItem[]> {
  const result: InboxItem[] = []
  // Recent history only; every link carries the original list page to open the exact request.
  for (let page = 0; page < 5; page++) {
    const response = resident
      ? await api<OwnRequestsPage>(`/residence-requests/mine?page=${page}`)
      : await api<OwnRequest[]>(`/residence-requests?page=${page}`)
    const items = Array.isArray(response) ? response : response.items
    for (const request of items) {
      const vehicle = request.requestType === 'REGISTER_VEHICLE' || request.requestType === 'STOP_VEHICLE'
      const base = resident ? '/my-requests' : '/residence-requests'
      result.push({
        id: `request:${request.id}:${request.status}`, category: 'REQUEST',
        title: `${REQUEST_TYPE_LABELS[request.requestType]} — ${REQUEST_LABELS[request.status].toLowerCase()}`,
        description: request.reviewNote || (resident ? request.reason : `${request.requestedByName || request.headName || request.residentName || 'Cư dân'}${request.apartmentCode ? ` · Căn ${request.apartmentCode}` : ''}: ${request.reason}`),
        createdAt: request.reviewedAt || request.createdAt,
        href: `${base}?${new URLSearchParams({ requestId: request.id, page: String(page) })}`,
        tone: request.status === 'APPROVED' ? 'success' : request.status === 'REJECTED' ? 'danger' : request.status === 'PENDING' ? 'warning' : 'neutral',
        status: REQUEST_LABELS[request.status], detail: vehicle ? 'Yêu cầu phương tiện' : 'Yêu cầu cư trú',
      })
    }
    if (items.length < 20) break
  }
  return result
}

const pending = new Map<string, Promise<{ items: InboxItem[]; warning: string }>>()
export function loadNotifications(user: User) {
  const key = `${user.id}:${user.role}`
  const existing = pending.get(key)
  if (existing) return existing
  const resident = user.role === 'RESIDENT'
  const task = (async () => {
    const sources: { name: string; load: () => Promise<InboxItem[]> }[] = [
      { name: 'hóa đơn', load: async () => {
        if (resident) {
          const invoices = await billingApi.listMyInvoices()
          return invoices.map(invoice => ({
            id: `invoice:${invoice.id}:${invoice.status}`, category: 'INVOICE' as const,
            title: `Hóa đơn ${invoice.feePeriodName}`,
            description: invoice.status === 'PAID' ? 'Hóa đơn của bạn đã được thanh toán.' : invoice.status === 'OVERDUE' ? 'Hóa đơn của bạn đã quá hạn thanh toán.' : 'Bạn có hóa đơn cần thanh toán.',
            createdAt: invoice.issuedAt, href: `/my-invoices?invoiceId=${invoice.id}`,
            tone: invoice.status === 'PAID' ? 'success' as const : invoice.status === 'OVERDUE' ? 'danger' as const : 'warning' as const,
            status: invoice.status === 'PAID' ? 'Đã thanh toán' : invoice.status === 'OVERDUE' ? 'Quá hạn' : 'Chưa thanh toán',
            amount: invoice.status === 'PAID' ? invoice.totalAmount : Math.max(0, Number(invoice.totalAmount) - Number(invoice.paidAmount)), dueDate: invoice.dueDate,
          }))
        }
        return (await billingApi.listNotifications()).map(log => ({
          id: `log:${log.id}`, category: log.notificationType === 'DONATION_CAMPAIGN' ? 'DONATION' as const : log.invoiceId ? 'INVOICE' as const : 'SYSTEM' as const,
          title: log.subject, description: `${log.recipientEmail ? `Gửi đến ${log.recipientEmail}. ` : ''}${log.status === 'FAILED' ? log.errorMessage || 'Gửi thông báo không thành công.' : log.status === 'SENT' ? 'Thông báo đã được gửi.' : 'Thông báo chưa được gửi.'}`,
          createdAt: log.sentAt, href: log.invoiceId ? `/invoices/${log.invoiceId}` : log.notificationType === 'DONATION_CAMPAIGN' ? '/donation-campaigns' : `/notifications?category=SYSTEM&notificationId=${encodeURIComponent(`log:${log.id}`)}`,
          tone: log.status === 'FAILED' ? 'danger' as const : 'neutral' as const,
        }))
      } },
      { name: 'yêu cầu', load: () => requestNotifications(resident) },
      { name: 'đóng góp', load: async () => {
        const result = await api<{ items: Campaign[] }>('/donation-campaigns?status=OPEN&page=0&size=100')
        return result.items.map(campaign => ({ id: `campaign:${campaign.id}`, category: 'DONATION' as const,
          title: campaign.name, description: campaign.purpose, createdAt: campaign.createdAt || `${campaign.startsOn}T00:00:00+07:00`,
          dateOnly: !campaign.createdAt, href: `/donation-campaigns?campaignId=${campaign.id}&campaignCode=${encodeURIComponent(campaign.code)}`, tone: 'purple' as const,
          detail: `${campaign.startsOn.split('-').reverse().join('/')} – ${campaign.endsOn.split('-').reverse().join('/')}`,
        }))
      } },
    ]
    sources.push({ name: 'tin tức', load: async () => {
      const articles = await loadAnnouncements()
      return articles.flatMap(article => {
        const parts = article.date.split('/')
        if (parts.length !== 3) return []
        return [{ id: `news:${article.id}:${article.date}`, category: article.category === 'Quyên góp' ? 'DONATION' as const : 'NEWS' as const, title: article.title,
          description: article.summary, createdAt: `${parts[2]}-${parts[1].padStart(2, '0')}-${parts[0].padStart(2, '0')}T00:00:00+07:00`,
          dateOnly: true, href: `/news/${encodeURIComponent(article.id)}`, tone: article.category === 'Quyên góp' ? 'purple' as const : 'primary' as const }]
      })
    } })
    const results = await Promise.allSettled(sources.map(source => source.load()))
    const items: InboxItem[] = []
    const failed: string[] = []
    results.forEach((result, index) => { if (result.status === 'fulfilled') items.push(...result.value); else failed.push(sources[index].name) })
    const unique = Array.from(new Map(items.map(item => [item.id, item])).values())
    unique.sort((a, b) => (Date.parse(b.createdAt) || 0) - (Date.parse(a.createdAt) || 0) || a.id.localeCompare(b.id))
    return { items: unique, warning: failed.length ? `Chưa tải được thông báo ${failed.join(', ')}. Bạn có thể tải lại.` : '' }
  })()
  pending.set(key, task)
  void task.finally(() => { if (pending.get(key) === task) pending.delete(key) }).catch(() => {})
  return task
}
