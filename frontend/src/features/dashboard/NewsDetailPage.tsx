import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router';
import { api } from '../../lib/api';
import { loadAnnouncements } from './communityArticles';
import { ArticleBody } from './ArticleBody';
import { PageState } from '../../components/ui/PageState';
import { getAnnouncement, importBrowserArticles } from './communityArticles';
import type { CommunityAnnouncement } from './communityArticles';
import { useAuth } from '../auth/hooks/AuthProvider';

interface DonationTx {
  id: string;
  campaignId: string;
  amount: number;
  content: string;
  transactionDate: string;
}

export function NewsDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const isManager = user?.role === 'ADMIN' || user?.role === 'STAFF';
  const [items, setItems] = useState<CommunityAnnouncement[]>([]);
  const [article, setArticle] = useState<CommunityAnnouncement | null>(null);
  const [loading, setLoading] = useState(true), [loadError, setLoadError] = useState('');
  const [migrationError,setMigrationError] = useState('');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true); setLoadError(''); setArticle(null);
    void (async () => {
      try {
        if (isManager) {
          try { await importBrowserArticles(); }
          catch { if (!controller.signal.aborted) setMigrationError('Chưa chuyển được các bài cũ lên hệ thống. Bản gốc vẫn được giữ trong trình duyệt.'); }
        }
        const result = await getAnnouncement(id || '',controller.signal);
        if (!controller.signal.aborted) setArticle(result);
        const related = await loadAnnouncements(false,controller.signal);
        if (!controller.signal.aborted) setItems(related);
      } catch (cause) { if (!controller.signal.aborted) setLoadError(cause instanceof Error ? cause.message : 'Không tải được bài viết.'); }
      finally { if (!controller.signal.aborted) setLoading(false); }
    })();
    return () => controller.abort();
  }, [id,isManager,attempt]);
  const related = items.filter(x => x.id !== article?.id && x.hidden !== true);
  const [donations, setDonations] = useState<DonationTx[]>([]);
  const [donationsLoading, setDonationsLoading] = useState(false);
  const [donationsError, setDonationsError] = useState('');

  useEffect(() => {
    if (article?.category !== 'Quyên góp') return;
    const controller = new AbortController();
    setDonations([]); setDonationsLoading(true); setDonationsError('');
    api<DonationTx[]>(`/community-articles/${encodeURIComponent(article.id)}/donations`, { signal: controller.signal })
      .then((list) => { if (!controller.signal.aborted) setDonations(list.filter((d) => d.campaignId === article.id)); })
      .catch(() => { if (!controller.signal.aborted) setDonationsError('Chưa tải được lịch sử quyên góp. Vui lòng tải lại trang.'); })
      .finally(() => { if (!controller.signal.aborted) setDonationsLoading(false); });
    return () => controller.abort();
  }, [article?.id, article?.category]);

  if (loading) return <PageState kind="loading" title="Đang tải bài viết…" />;
  if (loadError) return <PageState kind="error" title="Không tải được bài viết" description={loadError} onRetry={() => setAttempt(value => value + 1)} />;
  if (!article) {
    return (
      <div className="surface-card" style={{ maxWidth: '720px', margin: '32px auto', padding: '32px', backgroundColor: '#fff', borderRadius: '16px', border: '1px solid #e2e8f0', textAlign: 'center' }}>
        <h2>Không tìm thấy bài viết</h2>
        <p style={{ color: '#64748b' }}>Bài viết này có thể đang tạm ẩn, đã bị xóa hoặc đường dẫn không hợp lệ.</p>
        <Link to="/news" className="btn btn-primary" style={{ marginTop: '12px', display: 'inline-block', textDecoration: 'none' }}>
          Quay lại Tin tức
        </Link>
      </div>
    );
  }

  return (
    <div style={{ maxWidth: '860px', margin: '0 auto', display: 'flex', flexDirection: 'column', gap: '20px' }}>
      <div>
        <Link to="/news" style={{ fontSize: '14px', fontWeight: 500, color: '#2563eb', textDecoration: 'none' }}>
          ← Quay lại Tin tức & Sự kiện
        </Link>
      </div>
      <article className="surface-card" style={{ padding: '28px', backgroundColor: '#fff', borderRadius: '16px', border: '1px solid #e2e8f0', overflowWrap: 'anywhere', wordBreak: 'break-word' }}>
      {article.hidden && <p className="article-hidden-badge">Đã tạm ẩn · Chỉ ban quản lý xem được bài viết này.</p>}
      <ArticleBody article={article} />
      {migrationError && <p className="article-error" role="alert">{migrationError}</p>}

      {article.category === 'Quyên góp' && (
        <div style={{ marginTop: '24px', display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '12px', padding: '16px 20px', borderRadius: '14px', backgroundColor: '#f0fdf4', border: '1px solid #bbf7d0' }}>
            <div>
              <div style={{ fontSize: '13px', color: '#166534', fontWeight: 500 }}>Tổng số tiền đã quyên góp được</div>
              <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'baseline', gap: '8px', fontSize: '22px', fontWeight: 700, color: '#059669' }}>
                <span style={{ whiteSpace: 'nowrap' }}>{donationsLoading ? 'Đang tải…' : donationsError ? '—' : `${new Intl.NumberFormat('vi-VN').format(donations.reduce((s, d) => s + d.amount, 0))} đ`}</span>
                {!donationsLoading && !donationsError && <span style={{ fontSize: '13px', fontWeight: 500, color: '#475569', whiteSpace: 'nowrap' }}>({donations.length} lượt ủng hộ)</span>}
              </div>
            </div>
            {article.donationCampaignId && article.donationCampaign?.status === 'OPEN' && <Link className="ui-button ui-button--primary" to={`/donation-campaigns?campaignId=${article.donationCampaignId}`}>Quyên góp ngay</Link>}
          </div>
          {article.donationCampaign && <p style={{ margin: 0, color: '#475569' }}>Đợt quyên góp: <strong>{article.donationCampaign.name}</strong> · {article.donationCampaign.status === 'CLOSED' ? 'Đã kết thúc' : `${article.donationCampaign.startsOn.split('-').reverse().join('/')} – ${article.donationCampaign.endsOn.split('-').reverse().join('/')}`}</p>}
          {!article.donationCampaignId && <p>Bài viết chưa được liên kết với đợt quyên góp.{isManager ? ' Chọn Chỉnh sửa trong danh sách tin tức để liên kết đợt đã có hoặc tạo mới.' : ''}</p>}



          <div style={{ padding: '16px 20px', borderRadius: '14px', backgroundColor: '#fff', border: '1px solid #e2e8f0' }}>
            <h3 style={{ margin: '0 0 12px', fontSize: '15px', fontWeight: 700, color: '#0f172a' }}>Lịch sử quyên góp công khai</h3>
            {donationsLoading ? <p role="status">Đang tải lịch sử quyên góp…</p> : donationsError ? <p role="alert" className="article-error">{donationsError}</p> : donations.length === 0 ? (
              <p style={{ margin: 0, fontSize: '13px', color: '#64748b' }}>Chưa có lượt quyên góp nào cho đợt này.</p>
            ) : (
              <div style={{ overflowX: 'auto' }}>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
                  <thead>
                    <tr style={{ borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#64748b', fontSize: '12px' }}>
                      <th style={{ padding: '8px 10px' }}>Thời gian</th>
                      <th style={{ padding: '8px 10px' }}>Nội dung đóng góp</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>Số tiền</th>
                    </tr>
                  </thead>
                  <tbody>
                    {donations.map((d) => (
                      <tr key={d.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                        <td style={{ padding: '8px 10px', color: '#64748b', whiteSpace: 'nowrap' }}>{d.transactionDate}</td>
                        <td style={{ padding: '8px 10px', color: '#334155' }}>{d.content}</td>
                        <td style={{ padding: '8px 10px', textAlign: 'right', fontWeight: 600, color: '#059669', whiteSpace: 'nowrap' }}>
                          +{new Intl.NumberFormat('vi-VN').format(d.amount)} đ
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
      </article>

      {related.length > 0 && (
        <section className="surface-card" style={{ padding: '20px 24px', backgroundColor: '#fff', borderRadius: '16px', border: '1px solid #e2e8f0' }}>
          <h2 style={{ margin: '0 0 14px', fontSize: '17px', fontWeight: 700, color: '#0f172a' }}>Tin tức khác</h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: '12px' }}>
            {related
              .slice(0, 3)
              .map((other) => (
                <Link
                  key={other.id}
                  to={`/news/${other.id}`}
                  style={{ display: 'block', padding: '12px', borderRadius: '10px', border: '1px solid #f1f5f9', backgroundColor: '#f8fafc', textDecoration: 'none', color: 'inherit' }}
                >
                  <span style={{ fontSize: '11px', fontWeight: 600, color: '#2563eb' }}>{other.category} • {other.date}</span>
                  <div style={{ marginTop: '4px', fontSize: '14px', fontWeight: 600, color: '#0f172a' }}>{other.title}</div>
                </Link>
              ))}
          </div>
        </section>
      )}
    </div>
  );
}
