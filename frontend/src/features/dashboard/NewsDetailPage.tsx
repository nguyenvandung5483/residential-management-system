import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router';
import { api } from '../../lib/api';
import { loadAnnouncements } from './CommunityEventsSection';

interface DonationTx {
  id: string;
  campaignId: string;
  amount: number;
  content: string;
  transactionDate: string;
}

export function NewsDetailPage() {
  const { id } = useParams<{ id: string }>();
  const items = loadAnnouncements();
  const article = items.find((x) => x.id === id);
  const [showQr, setShowQr] = useState(false);
  const [donations, setDonations] = useState<DonationTx[]>([]);

  useEffect(() => {
    if (article?.category !== 'Quyên góp') return;
    api<DonationTx[]>('/donations')
      .then((list) => setDonations(list.filter((d) => d.campaignId === article.id)))
      .catch(() => {});
  }, [article?.id, article?.category]);

  if (!article) {
    return (
      <div className="surface-card" style={{ maxWidth: '720px', margin: '32px auto', padding: '32px', backgroundColor: '#fff', borderRadius: '16px', border: '1px solid #e2e8f0', textAlign: 'center' }}>
        <h2>Không tìm thấy bài viết</h2>
        <p style={{ color: '#64748b' }}>Bài viết này có thể đã bị xóa hoặc đường dẫn không hợp lệ.</p>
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
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
        <span
          style={{
            padding: '4px 12px',
            borderRadius: '999px',
            fontSize: '12px',
            fontWeight: 600,
            backgroundColor: article.category === 'Sự kiện' ? '#dbeafe' : article.category === 'Bảo trì' ? '#fef3c7' : '#fee2e2',
            color: article.category === 'Sự kiện' ? '#1d4ed8' : article.category === 'Bảo trì' ? '#b45309' : '#b91c1c',
          }}
        >
          {article.category}
        </span>
        <span style={{ fontSize: '13px', color: '#64748b' }}>Ngày đăng: {article.date}</span>
      </div>

      <h1 style={{ margin: '0 0 16px', fontSize: '28px', fontWeight: 700, color: '#0f172a', lineHeight: 1.3 }}>
        {article.title}
      </h1>

      {article.imageUrl && (
        <img
          src={article.imageUrl}
          alt={article.title}
          style={{ width: '100%', maxHeight: '420px', objectFit: 'cover', borderRadius: '12px', marginBottom: '20px' }}
        />
      )}

      <p style={{ fontSize: '16px', fontWeight: 500, color: '#334155', lineHeight: 1.6, marginBottom: '16px' }}>
        {article.summary}
      </p>

      <div
        style={{ fontSize: '15px', color: '#1e293b', lineHeight: 1.75, borderTop: '1px solid #f1f5f9', paddingTop: '16px' }}
        dangerouslySetInnerHTML={{ __html: article.content }}
      />

      {article.category === 'Quyên góp' && (
        <div style={{ marginTop: '24px', display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '12px', padding: '16px 20px', borderRadius: '14px', backgroundColor: '#f0fdf4', border: '1px solid #bbf7d0' }}>
            <div>
              <div style={{ fontSize: '13px', color: '#166534', fontWeight: 500 }}>Tổng số tiền đã quyên góp được</div>
              <div style={{ fontSize: '22px', fontWeight: 700, color: '#059669' }}>
                {new Intl.NumberFormat('vi-VN').format(donations.reduce((s, d) => s + d.amount, 0))} đ
                <span style={{ fontSize: '13px', fontWeight: 500, color: '#475569', marginLeft: '8px' }}>({donations.length} lượt ủng hộ)</span>
              </div>
            </div>
            <button type="button" className="btn btn-primary" onClick={() => setShowQr((p) => !p)}>
              {showQr ? 'Ẩn mã QR' : 'Quyên góp ngay'}
            </button>
          </div>

          {showQr && (
            <div style={{ padding: '20px', borderRadius: '14px', backgroundColor: '#f8fafc', border: '1px solid #cbd5e1', display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: '20px' }}>
              <img
                src={`https://img.vietqr.io/image/MB-0855208098-compact2.png?addInfo=${encodeURIComponent('UNG HO ' + article.id)}&accountName=${encodeURIComponent('VU NGOC DUONG')}`}
                alt="VietQR Quyên góp"
                style={{ width: '200px', height: '200px', objectFit: 'contain', backgroundColor: '#fff', borderRadius: '12px', padding: '8px', border: '1px solid #e2e8f0' }}
              />
              <div style={{ flex: 1, minWidth: '220px' }}>
                <h3 style={{ margin: '0 0 8px', fontSize: '17px', fontWeight: 700, color: '#0f172a' }}>Quét mã VietQR để ủng hộ</h3>
                <p style={{ margin: '0 0 10px', fontSize: '13px', color: '#475569' }}>
                  Mọi đóng góp của Quý cư dân đều được ghi nhận công khai và chuyển trực tiếp tới quỹ của chương trình.
                </p>
                <div style={{ fontSize: '13px', color: '#1e293b', display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <div>Ngân hàng: <strong>MB Bank</strong></div>
                  <div>Số tài khoản: <strong>0855208098</strong></div>
                  <div>Chủ tài khoản: <strong>VU NGOC DUONG</strong></div>
                  <div>Nội dung CK: <strong style={{ color: '#2563eb' }}>UNG HO {article.id}</strong></div>
                </div>
              </div>
            </div>
          )}

          <div style={{ padding: '16px 20px', borderRadius: '14px', backgroundColor: '#fff', border: '1px solid #e2e8f0' }}>
            <h3 style={{ margin: '0 0 12px', fontSize: '15px', fontWeight: 700, color: '#0f172a' }}>Lịch sử quyên góp công khai</h3>
            {donations.length === 0 ? (
              <p style={{ margin: 0, fontSize: '13px', color: '#64748b' }}>Chưa có lượt quyên góp nào cho đợt này.</p>
            ) : (
              <div style={{ overflowX: 'auto' }}>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
                  <thead>
                    <tr style={{ borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#64748b', fontSize: '12px' }}>
                      <th style={{ padding: '8px 10px' }}>Thời gian</th>
                      <th style={{ padding: '8px 10px' }}>Nội dung CK</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>Số tiền</th>
                    </tr>
                  </thead>
                  <tbody>
                    {donations.map((d) => (
                      <tr key={d.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                        <td style={{ padding: '8px 10px', color: '#64748b' }}>{d.transactionDate}</td>
                        <td style={{ padding: '8px 10px', color: '#334155' }}>{d.content}</td>
                        <td style={{ padding: '8px 10px', textAlign: 'right', fontWeight: 600, color: '#059669' }}>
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

      {items.filter((x) => x.id !== article.id).length > 0 && (
        <section className="surface-card" style={{ padding: '20px 24px', backgroundColor: '#fff', borderRadius: '16px', border: '1px solid #e2e8f0' }}>
          <h2 style={{ margin: '0 0 14px', fontSize: '17px', fontWeight: 700, color: '#0f172a' }}>Tin tức khác</h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: '12px' }}>
            {items
              .filter((x) => x.id !== article.id)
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
