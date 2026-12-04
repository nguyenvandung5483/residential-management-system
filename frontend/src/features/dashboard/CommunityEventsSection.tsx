import { useRef, useState } from 'react';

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
    summary: 'Quý cư dân vui lòng kiểm tra hóa đơn và thanh toán qua mã VietQR trước hạn.',
    content: 'Hóa đơn phí quản lý và dịch vụ tháng 12/2026 đã được phát hành. Quý cư dân có thể xem chi tiết tại mục Hóa đơn của tôi và quét mã VietQR để thanh toán nhanh chóng.',
  },
];

export function loadAnnouncements(): CommunityAnnouncement[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed) && parsed.length > 0) return parsed;
    }
  } catch {
    // ignore
  }
  return DEFAULT_ANNOUNCEMENTS;
}

export function CommunityEventsSection({ isAdmin }: { isAdmin: boolean }) {
  const [items, setItems] = useState<CommunityAnnouncement[]>(loadAnnouncements);
  const [selected, setSelected] = useState<CommunityAnnouncement | null>(null);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState<'Thông báo' | 'Sự kiện' | 'Bảo trì' | 'Quyên góp'>('Thông báo');
  const [date, setDate] = useState('');
  const [summary, setSummary] = useState('');
  const [content, setContent] = useState('');
  const [imageUrl, setImageUrl] = useState<string>('');
  const [imageLayout, setImageLayout] = useState<'top' | 'left' | 'right'>('top');
  const [posX, setPosX] = useState(50);
  const [posY, setPosY] = useState(50);
  const [dragging, setDragging] = useState(false);
  const [showPreview, setShowPreview] = useState(false);
  const editorRef = useRef<HTMLDivElement>(null);

  const execCmd = (cmd: string, value?: string) => {
    document.execCommand(cmd, false, value);
    if (editorRef.current) {
      setContent(editorRef.current.innerHTML);
    }
  };

  const handleImageUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setImageUrl(reader.result);
      }
    };
    reader.readAsDataURL(file);
  };

  const saveItems = (next: CommunityAnnouncement[]) => {
    setItems(next);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  };

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !summary.trim()) return;
    const newItem: CommunityAnnouncement = {
      id: String(Date.now()),
      title: title.trim(),
      category,
      date: date.trim() || new Date().toLocaleDateString('vi-VN'),
      summary: summary.trim(),
      content: content.trim() || summary.trim(),
      imageUrl: imageUrl || undefined,
      imageLayout,
      imagePosition: `${posX}% ${posY}%`,
    };
    saveItems([newItem, ...items]);
    setTitle('');
    setDate('');
    setSummary('');
    setContent('');
    setImageUrl('');
    setPosX(50);
    setPosY(50);
  };

  const handleDelete = (id: string) => {
    saveItems(items.filter((x) => x.id !== id));
  };

  return (
    <section style={{ marginTop: '28px' }}>
      <div style={{ textAlign: 'center', marginBottom: '20px' }}>
        <h2 style={{ margin: 0, fontSize: '22px', fontWeight: 700, color: '#0f172a' }}>
          Thông báo & Sự kiện Chung cư BlueMoon
        </h2>
        <div style={{ width: '48px', height: '3px', backgroundColor: '#dc2626', margin: '10px auto' }} />
        <p style={{ margin: 0, fontSize: '14px', color: '#64748b' }}>
          {isAdmin
            ? 'Tạo mới và quản lý các thông báo, lịch bảo trì, sự kiện gửi tới toàn thể cư dân.'
            : 'Cập nhật nhanh các thông báo mới nhất, lịch bảo trì và sự kiện cộng đồng tại BlueMoon.'}
        </p>
      </div>

      {isAdmin && (
        <form
          onSubmit={handleCreate}
          className="surface-card"
          style={{
            backgroundColor: '#fff',
            borderRadius: '14px',
            border: '1px solid #e2e8f0',
            padding: '20px',
            marginBottom: '20px',
            display: 'grid',
            gap: '12px',
          }}
        >
          <h3 style={{ margin: 0, fontSize: '16px', fontWeight: 600 }}>Đăng thông báo / sự kiện mới</h3>
          <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr 1fr', gap: '10px' }}>
            <input
              type="text"
              placeholder="Tiêu đề thông báo / sự kiện..."
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
              style={{ padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
            />
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value as 'Thông báo' | 'Sự kiện' | 'Bảo trì' | 'Quyên góp')}
              style={{ padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
            >
              <option value="Thông báo">Thông báo</option>
              <option value="Sự kiện">Sự kiện</option>
              <option value="Bảo trì">Bảo trì</option>
              <option value="Quyên góp">Quyên góp</option>
            </select>
            <input
              type="text"
              placeholder="Ngày (vd: 20/12/2026)"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              style={{ padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
            />
          </div>
          <input
            type="text"
            placeholder="Mô tả ngắn hiển thị ngoài thẻ..."
            value={summary}
            onChange={(e) => setSummary(e.target.value)}
            required
            style={{ padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
          />
          <div style={{ border: '1px solid #cbd5e1', borderRadius: '10px', overflow: 'hidden' }}>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px', padding: '8px 10px', backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0' }}>
              <button type="button" onClick={() => execCmd('bold')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontWeight: 700, cursor: 'pointer' }} title="In đậm">B</button>
              <button type="button" onClick={() => execCmd('italic')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontStyle: 'italic', cursor: 'pointer' }} title="In nghiêng">I</button>
              <button type="button" onClick={() => execCmd('underline')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', textDecoration: 'underline', cursor: 'pointer' }} title="Gạch chân">U</button>
              <button type="button" onClick={() => execCmd('formatBlock', 'H3')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontSize: '12px', fontWeight: 600, cursor: 'pointer' }}>Tiêu đề</button>
              <button type="button" onClick={() => execCmd('insertUnorderedList')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontSize: '12px', cursor: 'pointer' }}>• Danh sách</button>
              <button type="button" onClick={() => execCmd('justifyLeft')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontSize: '12px', cursor: 'pointer' }}>Căn trái</button>
              <button type="button" onClick={() => execCmd('justifyCenter')} style={{ padding: '4px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', background: '#fff', fontSize: '12px', cursor: 'pointer' }}>Căn giữa</button>
            </div>
            <div
              ref={editorRef}
              contentEditable
              suppressContentEditableWarning
              onInput={(e) => setContent(e.currentTarget.innerHTML)}
              style={{ minHeight: '140px', padding: '12px 14px', fontSize: '14px', lineHeight: 1.6, outline: 'none', backgroundColor: '#fff' }}
              data-placeholder="Soạn nội dung bài viết tại đây (giống Blogger)..."
            />
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '12px' }}>
            <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: '8px' }}>
              <label style={{ display: 'inline-flex', alignItems: 'center', gap: '8px', cursor: 'pointer', fontSize: '13px', fontWeight: 500, color: '#2563eb', padding: '6px 12px', borderRadius: '8px', backgroundColor: '#eff6ff', border: '1px solid #bfdbfe' }}>
                📷 Thêm ảnh bài viết
                <input type="file" accept="image/*" onChange={handleImageUpload} style={{ display: 'none' }} />
              </label>
              <select
                value={imageLayout}
                onChange={(e) => setImageLayout(e.target.value as 'top' | 'left' | 'right')}
                style={{ padding: '6px 10px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '13px' }}
                title="Bố cục ảnh"
              >
                <option value="top">Bố cục: Ảnh trên</option>
                <option value="left">Bố cục: Ảnh trái</option>
                <option value="right">Bố cục: Ảnh phải</option>
              </select>
            </div>
            <div style={{ display: 'flex', gap: '8px' }}>
              <button type="button" className="btn btn-secondary" onClick={() => setShowPreview((p) => !p)}>
                {showPreview ? 'Ẩn xem trước' : 'Xem trước Slide'}
              </button>
              <button type="submit" className="btn btn-primary">
                Đăng bài viết
              </button>
            </div>
          </div>
          {imageUrl && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <span style={{ fontSize: '12px', color: '#64748b' }}>
                Kéo chuột trực tiếp trên ảnh để căn chỉnh vị trí hiển thị ({posX}%, {posY}%):
              </span>
              <div
                onMouseDown={() => setDragging(true)}
                onMouseUp={() => setDragging(false)}
                onMouseLeave={() => setDragging(false)}
                onMouseMove={(e) => {
                  if (!dragging) return;
                  const rect = e.currentTarget.getBoundingClientRect();
                  const x = Math.max(0, Math.min(100, Math.round(((e.clientX - rect.left) / rect.width) * 100)));
                  const y = Math.max(0, Math.min(100, Math.round(((e.clientY - rect.top) / rect.height) * 100)));
                  setPosX(x);
                  setPosY(y);
                }}
                style={{ position: 'relative', width: '280px', height: '160px', cursor: dragging ? 'grabbing' : 'grab', borderRadius: '10px', overflow: 'hidden', border: '2px solid #3b82f6' }}
              >
                <img
                  src={imageUrl}
                  alt="Preview"
                  draggable={false}
                  style={{ width: '100%', height: '100%', objectFit: 'cover', objectPosition: `${posX}% ${posY}%`, userSelect: 'none' }}
                />
                <button
                  type="button"
                  onClick={() => setImageUrl('')}
                  style={{ position: 'absolute', top: '6px', right: '6px', background: 'rgba(15,23,42,0.75)', color: '#fff', border: 'none', borderRadius: '999px', width: '24px', height: '24px', cursor: 'pointer', fontSize: '12px' }}
                >
                  ✕
                </button>
              </div>
            </div>
          )}
          {showPreview && (
            <div style={{ marginTop: '8px', padding: '16px', borderRadius: '12px', backgroundColor: '#f8fafc', border: '1px dashed #94a3b8' }}>
              <div style={{ fontSize: '12px', fontWeight: 600, color: '#64748b', marginBottom: '10px' }}>XEM TRƯỚC SLIDE BÀI VIẾT</div>
              <div
                style={{
                  maxWidth: imageLayout === 'top' ? '340px' : '560px',
                  backgroundColor: '#fff',
                  borderRadius: '14px',
                  border: '1px solid #e2e8f0',
                  padding: '16px',
                  overflowWrap: 'anywhere',
                  display: 'flex',
                  flexDirection: imageLayout === 'top' ? 'column' : imageLayout === 'left' ? 'row' : 'row-reverse',
                  gap: '14px',
                  alignItems: 'stretch',
                }}
              >
                {imageUrl && (
                  <img
                    src={imageUrl}
                    alt="Preview"
                    style={{
                      width: imageLayout === 'top' ? '100%' : '180px',
                      height: '160px',
                      objectFit: 'cover',
                      objectPosition: `${posX}% ${posY}%`,
                      borderRadius: '10px',
                      flexShrink: 0,
                    }}
                  />
                )}
                <div style={{ flex: 1 }}>
                  <span style={{ fontSize: '11px', fontWeight: 600, color: '#2563eb' }}>{category} • {date || new Date().toLocaleDateString('vi-VN')}</span>
                  <h4 style={{ margin: '6px 0', fontSize: '16px', fontWeight: 600, color: '#0f172a' }}>{title || '(Chưa có tiêu đề)'}</h4>
                  <p style={{ margin: 0, fontSize: '13px', color: '#475569', lineHeight: 1.5 }}>{summary || '(Chưa có mô tả ngắn)'}</p>
                </div>
              </div>
            </div>
          )}
        </form>
      )}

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
              {item.imageUrl && (
                <img
                  src={item.imageUrl}
                  alt={item.title}
                  style={{ width: '100%', height: '160px', objectFit: 'cover', borderRadius: '10px', marginBottom: '12px' }}
                />
              )}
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
                  <button type="button" className="btn btn-secondary" onClick={() => handleDelete(item.id)} style={{ padding: '4px 10px', fontSize: '12px', color: '#dc2626' }}>
                    Xóa
                  </button>
                )}
              </div>
            </div>
          </div>
        ))}
      </div>

      {selected && (
        <div
          role="dialog"
          aria-modal="true"
          style={{
            position: 'fixed',
            inset: 0,
            zIndex: 1000,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            backgroundColor: 'rgba(15, 23, 42, 0.5)',
            padding: '16px',
          }}
        >
          <div style={{ width: '100%', maxWidth: '500px', backgroundColor: '#fff', borderRadius: '16px', padding: '24px' }}>
            {selected.imageUrl && (
              <img
                src={selected.imageUrl}
                alt={selected.title}
                style={{ width: '100%', maxHeight: '260px', objectFit: 'cover', borderRadius: '12px', marginBottom: '14px' }}
              />
            )}
            <span style={{ fontSize: '12px', fontWeight: 600, color: '#2563eb' }}>{selected.category} • {selected.date}</span>
            <h3 style={{ margin: '8px 0 12px', fontSize: '20px', fontWeight: 700 }}>{selected.title}</h3>
            <p style={{ margin: 0, fontSize: '14px', color: '#334155', lineHeight: 1.6 }}>{selected.content}</p>
            <div style={{ marginTop: '20px', textAlign: 'right' }}>
              <button type="button" className="btn btn-primary" onClick={() => setSelected(null)}>
                Đóng
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
