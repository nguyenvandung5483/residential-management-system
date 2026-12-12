import { api } from '../../lib/api'

export interface DonationCampaignOption {
  id: string | number; code: string; name: string; purpose: string; startsOn: string; endsOn: string; status: 'OPEN' | 'CLOSED'
}
export interface NewArticleCampaign { name: string; purpose: string; startsOn: string; endsOn: string }
export interface CommunityAnnouncement {
  id: string; revision?: number; title: string; category: 'Thông báo' | 'Sự kiện' | 'Bảo trì' | 'Quyên góp'; date: string
  summary: string; content: string; imageUrl?: string; imageLayout?: 'top' | 'left' | 'right'; imagePosition?: string
  author?: string; imageCaption?: string; hidden?: boolean; donationCampaignId?: string; donationCampaign?: DonationCampaignOption
}
export type ArticlePublication = CommunityAnnouncement & { newDonationCampaign?: NewArticleCampaign }
export const LEGACY_ARTICLES_KEY = 'bluemoon_community_announcements_v1'

function payload(article: ArticlePublication) {
  const { id, revision, title, category, date, summary, content, imageUrl, imageLayout, imagePosition, author, imageCaption, hidden, donationCampaignId, newDonationCampaign } = article
  return { id, revision, title, category, date, summary, content, imageUrl, imageLayout, imagePosition, author, imageCaption, hidden, donationCampaignId, newDonationCampaign }
}
async function write<T>(path: string, method: string, body?: unknown): Promise<T> {
  const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
  const result = await api<T>(path, { method, headers: { [csrf.headerName]: csrf.token }, body: body === undefined ? undefined : JSON.stringify(body) })
  window.dispatchEvent(new Event('community-articles:changed'))
  return result
}
export function loadAnnouncements(includeHidden = false, signal?: AbortSignal) {
  return api<CommunityAnnouncement[]>(`/community-articles?includeHidden=${includeHidden}`, { signal })
}
export function getAnnouncement(id: string, signal?: AbortSignal) {
  return api<CommunityAnnouncement>(`/community-articles/${encodeURIComponent(id)}`, { signal })
}
export function publishAnnouncement(article: ArticlePublication, editing: boolean) {
  return write<CommunityAnnouncement>(editing ? `/community-articles/${encodeURIComponent(article.id)}` : '/community-articles', editing ? 'PUT' : 'POST', payload(article))
}
export function setArticleVisibility(article: CommunityAnnouncement) {
  return write<CommunityAnnouncement>(`/community-articles/${encodeURIComponent(article.id)}/visibility`, 'PATCH', { hidden: !article.hidden, revision: article.revision })
}
export function deleteAnnouncement(article: CommunityAnnouncement) {
  return write<void>(`/community-articles/${encodeURIComponent(article.id)}?revision=${article.revision}`, 'DELETE')
}
let importing: Promise<number> | undefined
export function importBrowserArticles(): Promise<number> {
  if (importing) return importing
  importing = (async () => {
    let raw: string | null
    try { raw = localStorage.getItem(LEGACY_ARTICLES_KEY) } catch { return 0 }
    if (!raw) return 0
    const data: unknown = JSON.parse(raw)
    if (!Array.isArray(data)) throw new Error('Không đọc được các bài cũ trong trình duyệt. Bản gốc vẫn được giữ lại.')
    const articles = data.filter((item): item is ArticlePublication => Boolean(item && typeof item.id === 'string' && typeof item.title === 'string' && typeof item.summary === 'string' && typeof item.content === 'string'))
    let imported = 0
    for (let start = 0; start < articles.length; start += 20) {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const result = await api<{ imported: number }>('/community-articles/import', { method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(articles.slice(start, start + 20).map(payload)) })
      imported += result.imported
    }
    // Retain the original browser copy, including its images, even after a successful import.
    return imported
  })().finally(() => { importing = undefined })
  return importing
}
export async function loadArticleCampaigns(signal?: AbortSignal) {
  const campaigns: DonationCampaignOption[] = []
  for (let page = 0; ; page++) {
    const result = await api<{ items: DonationCampaignOption[]; totalPages: number }>(`/donation-campaigns?page=${page}&size=100`, { signal })
    campaigns.push(...result.items)
    if (page + 1 >= result.totalPages) return campaigns
  }
}
