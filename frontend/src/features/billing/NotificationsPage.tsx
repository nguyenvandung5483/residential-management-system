import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/hooks/AuthProvider';
import { billingApi, type InvoiceDto, type NotificationLogDto } from './billingApi';

export function NotificationsPage() {
  const { user } = useAuth();
  const [logs, setLogs] = useState<NotificationLogDto[]>([]);
  const [myInvoices, setMyInvoices] = useState<InvoiceDto[]>([]);
  const [filter, setFilter] = useState<'ALL' | 'INVOICE' | 'PAYMENT' | 'OTHER'>('ALL');
  const [loading, setLoading] = useState(true);

  const isResident = user?.role === 'RESIDENT';

  useEffect(() => {
    if (!user) return;
    setLoading(true);
    if (isResident) {
      billingApi.listMyInvoices()
        .then(setMyInvoices)
        .catch(() => {})
        .finally(() => setLoading(false));
    } else {
      billingApi.listNotifications()
        .then(setLogs)
        .catch(() => {})
        .finally(() => setLoading(false));
    }
  }, [user, isResident]);

  const getTargetLink = (log: NotificationLogDto) => {
    const subj = log.subject.toLowerCase();
    if (subj.includes('quyên góp')) return '/donations';
    if (subj.includes('mật khẩu')) return '/users';
    return '/invoices';
  };

  const filteredLogs = logs.filter((log) => {
    if (filter === 'ALL') return true;
    if (filter === 'INVOICE') return log.notificationType === 'INVOICE_ISSUED' || log.notificationType === 'PAYMENT_REMINDER';
    if (filter === 'PAYMENT') return log.notificationType === 'PAYMENT_SUCCESS';
    return true;
  });

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      <div>
        <h1 style={{ margin: 0, fontSize: '24px', fontWeight: 700, color: '#0f172a' }}>Thông báo hệ thống</h1>
        <p style={{ margin: '4px 0 0', fontSize: '14px', color: '#64748b' }}>
          Tổng hợp toàn bộ thông báo hóa đơn, thanh toán, quyên góp và tài khoản. Bấm vào từng thông báo để mở trang tương ứng.
        </p>
      </div>

      {!isResident && (
        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          {(['ALL', 'INVOICE', 'PAYMENT'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setFilter(tab)}
              className={filter === tab ? 'btn btn-primary' : 'btn btn-secondary'}
              style={{ padding: '6px 14px', fontSize: '13px' }}
            >
              {tab === 'ALL' ? 'Tất cả' : tab === 'INVOICE' ? 'Hóa đơn & Nhắc nợ' : 'Thanh toán & Quyên góp'}
            </button>
          ))}
        </div>
      )}

      <div className="surface-card" style={{ backgroundColor: '#fff', borderRadius: '14px', border: '1px solid #e2e8f0', overflow: 'hidden' }}>
        {loading ? (
          <div style={{ padding: '32px', textAlign: 'center', color: '#64748b' }}>Đang tải thông báo...</div>
        ) : isResident ? (
          myInvoices.length === 0 ? (
            <div style={{ padding: '32px', textAlign: 'center', color: '#64748b' }}>Bạn chưa có thông báo nào.</div>
          ) : (
            myInvoices.map((inv) => (
              <Link
                key={inv.id}
                to="/my-invoices"
                style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '14px 20px', borderBottom: '1px solid #f1f5f9', textDecoration: 'none', color: 'inherit' }}
              >
                <div>
                  <div style={{ fontSize: '14px', fontWeight: 600, color: '#0f172a' }}>{inv.feePeriodName}</div>
                  <div style={{ fontSize: '13px', color: inv.status === 'PAID' ? '#059669' : '#dc2626', marginTop: '2px', fontWeight: 500 }}>
                    {inv.status === 'PAID'
                      ? `✓ Đã thanh toán thành công (${new Intl.NumberFormat('vi-VN').format(inv.paidAmount)} đ)`
                      : `Cần đóng: ${new Intl.NumberFormat('vi-VN').format(inv.totalAmount - inv.paidAmount)} đ • Hạn: ${inv.dueDate}`}
                  </div>
                </div>
                <span style={{ fontSize: '13px', color: '#2563eb', fontWeight: 500 }}>Xem →</span>
              </Link>
            ))
          )
        ) : filteredLogs.length === 0 ? (
          <div style={{ padding: '32px', textAlign: 'center', color: '#64748b' }}>Chưa có thông báo nào.</div>
        ) : (
          filteredLogs.map((log) => (
            <Link
              key={log.id}
              to={getTargetLink(log)}
              style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '14px 20px', borderBottom: '1px solid #f1f5f9', textDecoration: 'none', color: 'inherit' }}
            >
              <div>
                <div style={{ fontSize: '14px', fontWeight: 600, color: '#0f172a' }}>{log.subject}</div>
                <div style={{ fontSize: '12px', color: '#64748b', marginTop: '4px' }}>
                  {log.recipientEmail || 'Hệ thống'} • {log.status} • {new Date(log.sentAt).toLocaleString('vi-VN')}
                </div>
              </div>
              <span style={{ fontSize: '13px', color: '#2563eb', fontWeight: 500, flexShrink: 0, marginLeft: '12px' }}>Mở →</span>
            </Link>
          ))
        )}
      </div>
    </div>
  );
}
