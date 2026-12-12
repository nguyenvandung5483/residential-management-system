import { getNewsIllustration } from './newsIllustration';
import { useEffect, useId, useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { IconButton } from '../../components/ui/ActionButton';
import { Tooltip } from '../../components/ui/Tooltip';
import { Button } from '../../components/ui/Button';
import { AppIcon } from '../../components/ui/AppIcon';
import { ArticleComposer } from './ArticleComposer';
import { useAuth } from '../auth/hooks/AuthProvider';

export { loadAnnouncements } from './communityArticles';
export type { CommunityAnnouncement } from './communityArticles';
import { loadAnnouncements, importBrowserArticles, publishAnnouncement, setArticleVisibility, deleteAnnouncement } from './communityArticles';
import type { CommunityAnnouncement } from './communityArticles';
import { PageState } from '../../components/ui/PageState';

export function CommunityEventsSection({ isAdmin }: { isAdmin: boolean }) {
  const { user } = useAuth();
  const [items, setItems] = useState<CommunityAnnouncement[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [busyId, setBusyId] = useState('');
  const [feedback, setFeedback] = useState('');
  const [error, setError] = useState('');
  const [composerOpen, setComposerOpen] = useState(false);
  const [composerMounted, setComposerMounted] = useState(false);
  const [editing, setEditing] = useState<CommunityAnnouncement | null>(null);
  const composerId = useId();
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    async function refresh() {
      try {
        const result = await loadAnnouncements(isAdmin, controller.signal);
        if (active) { setItems(result); setLoadError(''); }
      } catch (cause) { if (active) setLoadError(cause instanceof Error ? cause.message : 'Không tải được bài viết.'); }
      finally { if (active) setLoading(false); }
    }
    setLoading(true);
    void (async () => {
      if (isAdmin) {
        try { const count = await importBrowserArticles(); if (active && count) setFeedback(`Đã chuyển ${count} bài viết từ trình duyệt lên hệ thống. Bản gốc vẫn được giữ lại.`); }
        catch (cause) { if (active) setError(cause instanceof Error ? cause.message : 'Chưa chuyển được các bài cũ. Bản gốc vẫn được giữ lại.'); }
      }
      if (active) await refresh();
    })();
    window.addEventListener('focus', refresh);
    const timer = window.setInterval(refresh, 30000);
    return () => { active = false; controller.abort(); window.removeEventListener('focus', refresh); window.clearInterval(timer); };
  }, [isAdmin, attempt]);
  const handleDelete = async (article: CommunityAnnouncement) => {
    setBusyId(article.id);
    try { await deleteAnnouncement(article); setItems(current => current.filter(item => item.id !== article.id)); setError(''); }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không lưu được thay đổi.'); }
    finally { setBusyId(''); }
  };
  const handleVisibility = async (article: CommunityAnnouncement) => {
    setBusyId(article.id);
    try {
      const updated = await setArticleVisibility(article);
      setItems(current => current.map(item => item.id === article.id ? updated : item));
      setError(''); setFeedback(article.hidden ? 'Đã hiển thị lại bài viết.' : 'Đã tạm ẩn bài viết khỏi danh sách dành cho cư dân.');
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không lưu được thay đổi.'); }
    finally { setBusyId(''); }
  };

  return (
    <section style={{ marginTop: '28px' }}>

      {feedback && <p className="article-success" role="status">{feedback}</p>}
      {error && <p className="article-error" role="alert">{error}</p>}
      {isAdmin && <>
        <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: '20px' }}>
          <Button variant={composerOpen ? 'secondary' : 'primary'} aria-expanded={composerOpen} aria-controls={composerId}
            onClick={() => { setFeedback(''); setError(''); setEditing(null); setComposerMounted(true); setComposerOpen(open => editing ? true : !open); }}>
            <AppIcon name={composerOpen && !editing ? 'close' : 'pencil'} />{editing ? 'Đăng bài mới' : composerOpen ? 'Ẩn trình soạn' : 'Đăng bài'}
          </Button>
        </div>
        <div id={composerId} hidden={!composerOpen}>
          {composerMounted && <ArticleComposer key={editing?.id || 'new'} initialArticle={editing || undefined} onCancel={() => { setComposerOpen(false); setComposerMounted(false); setEditing(null); }} author={user?.fullName || 'Ban quản lý BlueMoon'} onPublish={async (article) => {
            const saved = await publishAnnouncement(article, Boolean(editing));
            setItems(current => editing ? current.map(item => item.id === editing.id ? saved : item) : [saved, ...current]);
            setError(''); setFeedback(editing ? 'Đã lưu thay đổi bài viết.' : 'Đã đăng bài viết thành công.'); setComposerOpen(false); setComposerMounted(false); setEditing(null);
          }} />}
        </div>
      </>}

      {loading ? <PageState kind="loading" title="Đang tải bài viết…" /> : loadError ? <PageState kind="error" title="Không tải được tin tức" description={loadError} onRetry={() => setAttempt(value => value + 1)} /> : items.length === 0 && <p>Chưa có bài viết nào.</p>}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(290px, 1fr))', gap: '16px' }}>
        {items.filter(item => isAdmin || item.hidden !== true).map((item) => (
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
              {item.hidden && <span className="article-hidden-badge"><EyeOff size={14} /> Đã tạm ẩn</span>}
              <p style={{ margin: 0, fontSize: '13px', color: '#475569', lineHeight: 1.5 }}>{item.summary}</p>
            </div>

            <div className="article-card-footer">
              <span>Ngày: {item.date}</span>
              <div className="article-card-actions">
                <IconButton action="view" label="Xem chi tiết" to={`/news/${item.id}`} />
                {isAdmin && <>
                  <IconButton action="edit" label="Chỉnh sửa" disabled={busyId === item.id} onClick={() => {
                    setEditing(item); setComposerMounted(true); setComposerOpen(true); setFeedback(''); setError('');
                    window.setTimeout(() => document.getElementById(composerId)?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 0);
                  }} />
                  <Tooltip label={item.hidden ? 'Hiện lại' : 'Tạm ẩn'}><Button disabled={busyId === item.id} variant="secondary" className="ui-action-button ui-icon-button ui-action--neutral" aria-label={item.hidden ? 'Hiện lại' : 'Tạm ẩn'} onClick={() => { void handleVisibility(item); }}>{item.hidden ? <Eye size={16} /> : <EyeOff size={16} />}</Button></Tooltip>
                </>}
                {isAdmin && <IconButton action="delete" label="Xóa" disabled={busyId === item.id} onClick={() => { void handleDelete(item); }} />}
              </div>
            </div>
          </div>
        ))}
      </div>

    </section>
  );
}
