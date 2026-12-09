import { getNewsIllustration } from './newsIllustration';
import { useId, useState } from 'react';
import { Button } from '../../components/ui/Button';
import { AppIcon } from '../../components/ui/AppIcon';
import { ArticleComposer } from './ArticleComposer';
import { useAuth } from '../auth/hooks/AuthProvider';

export interface CommunityAnnouncement {
  id: string;
  title: string;
  category: 'Thông báo' | 'Sự kiện' | 'Bảo trì' | 'Quyên góp';
  date: string;
  summary: string;
  content: string;
  imageUrl?: string;
  imageLayout?: 'top' | 'left' | 'right';
  imagePosition?: string;
  author?: string;
  imageCaption?: string;
}

const STORAGE_KEY = 'bluemoon_community_announcements_v1';

const DEFAULT_ANNOUNCEMENTS: CommunityAnnouncement[] = [
  {
    id: '1',
    title: 'Lịch bảo trì thang máy tòa A & B định kỳ tháng 12',
    category: 'Bảo trì',
    date: '10/12/2026',
    summary: 'Kiểm tra kỹ thuật và bảo dưỡng hệ thống cáp tải từ 08:30 đến 11:30.',
    content: 'Ban Quản Lý trân trọng thông báo lịch bảo trì thang máy định kỳ tại tòa A và tòa B vào sáng thứ Năm ngày 10/12/2026 (08:30 - 11:30). Trong thời gian này mỗi tòa sẽ tạm ngưng 1 thang để kỹ thuật viên kiểm tra an toàn.',
  },
  {
    id: '2',
    title: 'Ngày hội Kết nối Cư dân BlueMoon & Chợ phiên cuối tuần',
    category: 'Sự kiện',
    date: '14/12/2026',
    summary: 'Gian hàng ẩm thực, trò chơi thiếu nhi và giao lưu văn nghệ tại sảnh trung tâm.',
    content: 'Kính mời Quý cư dân cùng gia đình tham gia Ngày hội Kết nối Cư dân BlueMoon tổ chức tại khuôn viên sảnh trung tâm từ 16:00 - 20:30 Chủ Nhật ngày 14/12/2026.',
  },
  {
    id: '3',
    title: 'Thông báo thu phí quản lý & dịch vụ chung cư tháng 12/2026',
    category: 'Thông báo',
    date: '15/12/2026',
    summary: 'Quý cư dân vui lòng kiểm tra hóa đơn và thanh toán qua mã QR trước hạn.',
    content: 'Hóa đơn phí quản lý và dịch vụ tháng 12/2026 đã được phát hành. Quý cư dân có thể xem chi tiết tại mục Hóa đơn của tôi và quét mã QR để thanh toán nhanh chóng.',
  },
];

export function loadAnnouncements(): CommunityAnnouncement[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) return parsed.filter((item) => item && typeof item.id === 'string' && typeof item.title === 'string' && typeof item.content === 'string' && typeof item.summary === 'string');
    }
  } catch {
    // ignore
  }
  return DEFAULT_ANNOUNCEMENTS;
}

export function CommunityEventsSection({ isAdmin }: { isAdmin: boolean }) {
  const { user } = useAuth();
  const [items, setItems] = useState<CommunityAnnouncement[]>(loadAnnouncements);
  const [feedback, setFeedback] = useState('');
  const [error, setError] = useState('');
  const [composerOpen, setComposerOpen] = useState(false);
  const [composerMounted, setComposerMounted] = useState(false);
  const composerId = useId();
  const saveItems = (next: CommunityAnnouncement[]) => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    setItems(next);
  };
  const handleDelete = (id: string) => {
    try { saveItems(items.filter((item) => item.id !== id)); setError(''); }
    catch { setError('Không lưu được thay đổi. Vui lòng thử lại.'); }
  };

  return (
    <section style={{ marginTop: '28px' }}>
      <div style={{ textAlign: 'center', marginBottom: '20px' }}>
        <div
          style={{
            width: '48px',
            height: '48px',
            borderRadius: '14px',
            backgroundColor: '#eff6ff',
            color: '#2563eb',
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
            marginBottom: '10px',
          }}
          aria-hidden="true"
        >
          <svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
            <path d="M3 10v4a1 1 0 0 0 1 1h2l3.6 4.5a1 1 0 0 0 1.7-.7V15h1.7l5 3V6l-5 3H4a1 1 0 0 0-1 1zm17 1h2v2h-2v-2zm-.7-3.3 1.7-1 1 1.7-1.7 1-1-1.7zm0 8.6 1-1.7 1.7 1-1 1.7-1.7-1z" />
          </svg>
        </div>
        <h1 style={{ margin: '0 0 6px', fontSize: '26px', fontWeight: 800, color: '#0f172a' }}>Tin tức &amp; Sự kiện</h1>
        <p style={{ margin: 0, fontSize: '14px', color: '#64748b' }}>
          {isAdmin
            ? 'Tạo mới và quản lý các thông báo, lịch bảo trì, sự kiện gửi tới toàn thể cư dân.'
            : 'Cập nhật nhanh các thông báo mới nhất, lịch bảo trì và sự kiện cộng đồng tại BlueMoon.'}
        </p>
      </div>

      {feedback && <p className="article-success" role="status">{feedback}</p>}
      {error && <p className="article-error" role="alert">{error}</p>}
      {isAdmin && <>
        <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: '20px' }}>
          <Button variant={composerOpen ? 'secondary' : 'primary'} aria-expanded={composerOpen} aria-controls={composerId}
            onClick={() => { setComposerMounted(true); setComposerOpen(open => !open); }}>
            <AppIcon name={composerOpen ? 'close' : 'pencil'} />{composerOpen ? 'Ẩn trình soạn' : 'Đăng bài'}
          </Button>
        </div>
        <div id={composerId} hidden={!composerOpen}>
          {composerMounted && <ArticleComposer author={user?.fullName || 'Ban quản lý BlueMoon'} onPublish={(article) => {
            saveItems([article, ...items]); setError(''); setFeedback('Đã đăng bài viết thành công.'); setComposerOpen(false);
          }} />}
        </div>
      </>}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(290px, 1fr))', gap: '16px' }}>
        {items.map((item) => (
          <div
            key={item.id}
            className="surface-card"
            style={{
              backgroundColor: '#fff',
              borderRadius: '14px',
              border: '1px solid #e2e8f0',
              padding: '18px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'space-between',
              gap: '12px',
            }}
          >
            <div>
              <img
                src={item.imageUrl || getNewsIllustration(`${item.category || ''} ${item.title || ''}`)}
                alt={item.title}
                style={{ width: '100%', height: '150px', objectFit: 'cover', borderRadius: '10px', marginBottom: '12px' }}
              />
              <span
                style={{
                  display: 'inline-block',
                  padding: '2px 10px',
                  borderRadius: '999px',
                  fontSize: '11px',
                  fontWeight: 600,
                  backgroundColor: item.category === 'Sự kiện' ? '#dbeafe' : item.category === 'Bảo trì' ? '#fef3c7' : '#fee2e2',
                  color: item.category === 'Sự kiện' ? '#1d4ed8' : item.category === 'Bảo trì' ? '#b45309' : '#b91c1c',
                }}
              >
                {item.category}
              </span>
              <h3 style={{ margin: '10px 0 6px', fontSize: '16px', fontWeight: 600, color: '#0f172a', lineHeight: 1.4 }}>
                {item.title}
              </h3>
              <p style={{ margin: 0, fontSize: '13px', color: '#475569', lineHeight: 1.5 }}>{item.summary}</p>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', borderTop: '1px dashed #e2e8f0', paddingTop: '10px', fontSize: '12px', color: '#64748b' }}>
              <span>Ngày: {item.date}</span>
              <div style={{ display: 'flex', gap: '8px' }}>
                <a
                  href={`/news/${item.id}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn btn-secondary"
                  style={{ padding: '4px 10px', fontSize: '12px', textDecoration: 'none' }}
                >
                  Xem chi tiết
                </a>
                {isAdmin && (
                  <button
                    type="button"
                    className="btn"
                    onClick={() => handleDelete(item.id)}
                    style={{
                      padding: '4px 12px',
                      fontSize: '12px',
                      fontWeight: 600,
                      backgroundColor: '#FEE2E2',
                      color: '#DC2626',
                      border: '1px solid #FECACA',
                      borderRadius: '8px',
                    }}
                  >
                    Xóa
                  </button>
                )}
              </div>
            </div>
          </div>
        ))}
      </div>

    </section>
  );
}
