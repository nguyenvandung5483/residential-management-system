import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { ArrowRight, CalendarDays, ChevronRight, CircleAlert, ClipboardList, Clock, FileText, HandHeart, Heart, Newspaper, Receipt, UsersRound } from 'lucide-react'
import type { ReactNode } from 'react'
import { PageState } from '../../components/ui/PageState'
import { IconButton } from '../../components/ui/ActionButton'
import { api } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import { loadAnnouncements } from './communityArticles'
import type { CommunityAnnouncement } from './communityArticles'
import { safeArticleUrl } from './articleContent'
import { getNewsIllustration } from './newsIllustration'
import type { DashboardResponse } from '../reports/types'
import type { InvoiceDto } from '../billing/billingApi'
import { isResidentInvoiceOverdue, pendingResidentInvoices, residentToday } from './residentOverview'
import './resident-dashboard.css'

type Campaign = { id: number; code: string; name: string; purpose: string; startsOn: string; endsOn: string; status: 'OPEN' | 'CLOSED' }
type CampaignPage = { items: Campaign[]; totalPages: number }

function useResidentResource<T>(load: (signal: AbortSignal) => Promise<T>) {
  const [data, setData] = useState<T | null>(null)
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    load(controller.signal).then(result => { if (!controller.signal.aborted) setData(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu. Vui lòng thử lại.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [load, attempt])
  return { data, loading, error, retry: () => setAttempt(value => value + 1) }
}

const loadOverview = (signal: AbortSignal) => api<DashboardResponse>('/dashboard', { signal })
const loadInvoices = (signal: AbortSignal) => api<InvoiceDto[]>('/billing/invoices/my', { signal }).then(pendingResidentInvoices)
async function loadCampaign(signal: AbortSignal): Promise<Campaign | null> {
  const today = residentToday()
  for (let page = 0; ; page++) {
    const result = await api<CampaignPage>(`/donation-campaigns?status=OPEN&page=${page}&size=20`, { signal })
    const active = result.items.find(item => item.status === 'OPEN' && item.startsOn <= today && item.endsOn >= today)
    if (active) return active
    if (page + 1 >= result.totalPages) return null
  }
}
async function latestNews(signal?: AbortSignal) {
  const dateKey = (article: CommunityAnnouncement) => article.date.split('/').reverse().join('-')
  return (await loadAnnouncements(false, signal)).sort((a, b) => dateKey(b).localeCompare(dateKey(a))).slice(0, 3)
}

function SectionHeading({ icon, title, to }: { icon: ReactNode; title: string; to?: string }) {
  return <header className="resident-home-panel-heading">
    <h2><span className="resident-home-section-icon" aria-hidden="true">{icon}</span>{title}</h2>
    {to && <Link className="resident-home-all" to={to}>Xem tất cả <ArrowRight aria-hidden="true" /></Link>}
  </header>
}

export function ResidentDashboard() {
  const overview = useResidentResource(loadOverview)
  const invoices = useResidentResource(loadInvoices)
  const campaign = useResidentResource(loadCampaign)
  const [news, setNews] = useState<CommunityAnnouncement[]>([])
  const [newsError, setNewsError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    const refresh = () => { void latestNews(controller.signal).then(result => { if (!controller.signal.aborted) { setNews(result); setNewsError('') } }).catch(() => { if (!controller.signal.aborted) setNewsError('Chưa tải được tin tức. Vui lòng tải lại trang.') }) }
    refresh()
    window.addEventListener('focus', refresh)
    window.addEventListener('community-articles:changed', refresh)
    const timer = window.setInterval(refresh, 30000)
    return () => { controller.abort(); window.removeEventListener('focus', refresh); window.removeEventListener('community-articles:changed', refresh); window.clearInterval(timer) }
  }, [])
  const resident = overview.data?.resident

  const cards = resident ? [
    { title: 'Thành viên hộ', value: resident.activeMemberCount.toLocaleString('vi-VN'), description: resident.hasActiveHousehold ? `${resident.activeMemberCount.toLocaleString('vi-VN')} thành viên trong hộ` : 'Chưa có hộ đang cư trú', tone: 'blue', icon: <UsersRound />, to: '/my-household' },
    { title: 'Chưa thanh toán', value: formatMoney(resident.unpaidInvoiceAmount), description: `${resident.unpaidInvoiceCount.toLocaleString('vi-VN')} hóa đơn cần thanh toán`, tone: 'amber', icon: <Receipt />, to: '/my-invoices?status=UNPAID' },
    { title: 'Quá hạn', value: formatMoney(resident.overdueInvoiceAmount), description: `${resident.overdueInvoiceCount.toLocaleString('vi-VN')} hóa đơn quá hạn`, tone: 'red', icon: <CalendarDays />, to: '/my-invoices?status=UNPAID&overdue=true' },
    { title: 'Yêu cầu chờ duyệt', value: resident.pendingRequestCount.toLocaleString('vi-VN'), description: resident.pendingRequestCount ? `${resident.pendingRequestCount.toLocaleString('vi-VN')} yêu cầu đang chờ duyệt` : 'Không có yêu cầu chờ duyệt', tone: 'purple', icon: <ClipboardList />, to: '/my-requests?status=PENDING' },
  ] : []

  return <div className="resident-home">
    {newsError && <p role="alert">{newsError}</p>}
    <header className="resident-home-intro">
      {resident && <p>{resident.hasActiveHousehold ? `Căn hộ ${resident.apartmentCode} · Chuyển vào ngày ${formatDate(resident.moveInDate)}` : 'Tài khoản hiện chưa gắn với hộ gia đình đang cư trú.'}</p>}
    </header>
    {overview.loading ? <PageState kind="loading" title="Đang tải tổng quan cư dân…" /> : overview.error || !resident ?
      <PageState kind="error" title="Không tải được tổng quan cư dân" description={overview.error || 'Chưa có dữ liệu tổng quan.'} onRetry={overview.retry} /> :
      <section className="resident-home-summary" role="region" aria-label="Tổng quan hộ gia đình">
        {cards.map(card => <Link key={card.title} to={card.to} className={`resident-home-stat resident-home-stat--${card.tone}`}>
          <span className="resident-home-stat-icon" aria-hidden="true">{card.icon}</span>
          <div><h2>{card.title}</h2><strong>{card.value}</strong><p>{card.description}</p></div>
          <ChevronRight className="resident-home-stat-arrow" aria-hidden="true" />
        </Link>)}
      </section>}

    <section className="resident-home-panel resident-home-invoices" aria-label="Hóa đơn cần thanh toán">
      <SectionHeading icon={<FileText />} title="Hóa đơn cần thanh toán" to="/my-invoices?status=UNPAID" />
      {invoices.loading ? <PageState kind="loading" title="Đang tải hóa đơn…" /> : invoices.error ?
        <PageState kind="error" title="Không tải được hóa đơn" description={invoices.error} onRetry={invoices.retry} /> : !invoices.data?.length ?
        <div className="resident-home-empty"><FileText aria-hidden="true" /><p>Hiện bạn không có hóa đơn cần thanh toán.</p></div> :
        <div className="resident-home-table-scroll" role="region" aria-label="Hóa đơn chưa thanh toán" tabIndex={0}>
          <table className="resident-home-table"><caption className="ui-visually-hidden">Hóa đơn cần thanh toán của bạn</caption>
            <thead><tr><th scope="col">Hóa đơn</th><th scope="col">Số tiền</th><th scope="col">Trạng thái</th><th scope="col" className="resident-home-invoice-actions">Chi tiết</th></tr></thead>
            <tbody>{invoices.data.map(invoice => <tr key={invoice.id}>
              <td>{invoice.feePeriodName}</td><td className="resident-home-amount">{formatMoney(invoice.totalAmount)}</td>
              <td><span className={`resident-home-status ${isResidentInvoiceOverdue(invoice) ? 'is-overdue' : ''}`}>{isResidentInvoiceOverdue(invoice) ? <CircleAlert aria-hidden="true" /> : <Clock aria-hidden="true" />}{isResidentInvoiceOverdue(invoice) ? 'Quá hạn' : 'Chưa thanh toán'}</span></td>
              <td className="resident-home-invoice-actions"><IconButton action="view" label={`Xem hóa đơn ${invoice.feePeriodName}`} tooltipLabel="Xem hóa đơn" to={`/my-invoices?invoiceId=${invoice.id}`} /></td>
            </tr>)}</tbody>
          </table>
        </div>}
    </section>

    <div className="resident-home-bottom">
      <section className="resident-home-panel resident-home-news" aria-label="Tin tức mới nhất">
        <SectionHeading icon={<Newspaper />} title="Tin tức mới nhất" to="/news" />
        {news.length ? <ul className="resident-home-news-list">{news.map(article => <li key={article.id}>
          <Link to={`/news/${encodeURIComponent(article.id)}`} className="resident-home-news-item">
            <span className="resident-home-news-thumbnail" aria-hidden="true"><img src={article.imageUrl && safeArticleUrl(article.imageUrl, true) ? article.imageUrl : getNewsIllustration(`${article.category} ${article.title}`)} alt="" loading="lazy" /></span>
            <div><h3>{article.title}</h3><span className="resident-home-news-date"><CalendarDays aria-hidden="true" /><time>{article.date}</time></span></div>
          </Link>
        </li>)}</ul> : <div className="resident-home-empty"><p>Chưa có tin tức mới.</p></div>}
      </section>
      <section className="resident-home-panel resident-home-donation" aria-label="Đóng góp tự nguyện">
        <SectionHeading icon={<HandHeart />} title="Đóng góp tự nguyện" />
        {campaign.loading ? <PageState kind="loading" title="Đang tải chương trình đóng góp…" /> : campaign.error ?
          <PageState kind="error" title="Không tải được chương trình đóng góp" description={campaign.error} onRetry={campaign.retry} /> : campaign.data ?
          <div className="resident-home-campaign">
            <div className="resident-home-campaign-art" aria-hidden="true"><Heart /><HandHeart /></div>
            <div><h3>{campaign.data.name}</h3><p>{campaign.data.purpose}</p><Link className="resident-home-campaign-link" to={`/donation-campaigns?q=${encodeURIComponent(campaign.data.code)}`}>Xem chi tiết <ArrowRight aria-hidden="true" /></Link></div>
          </div> : <div className="resident-home-empty"><HandHeart aria-hidden="true" /><p>Hiện chưa có chương trình đóng góp đang diễn ra.</p><Link className="resident-home-all" to="/donation-campaigns">Xem các đợt đóng góp <ArrowRight aria-hidden="true" /></Link></div>}
      </section>
    </div>
  </div>
}
