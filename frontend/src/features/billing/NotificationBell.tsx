import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/hooks/AuthProvider';
import { billingApi, type InvoiceDto, type NotificationLogDto } from './billingApi';
import { api } from '../../lib/api';
import type { VehicleResultNotification as VehicleResult } from '../vehicles/types';

export function NotificationBell() {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  const [myInvoices, setMyInvoices] = useState<InvoiceDto[]>([]);
  const [logs, setLogs] = useState<NotificationLogDto[]>([]);
  const [vehicleResults, setVehicleResults] = useState<VehicleResult[]>([]);
  useEffect(() => {
    setVehicleResults([]);
    if (user?.role !== 'RESIDENT') return;
    let active = true;
    const controller = new AbortController();
    const refresh = () => api<VehicleResult[]>('/my-vehicles/notifications', { signal: controller.signal })
      .then(results => { if (active) setVehicleResults(results) }).catch(() => {});
    void refresh();
    const timer = window.setInterval(refresh, 30000);
    window.addEventListener('focus', refresh);
    window.addEventListener('vehicle-requests:changed', refresh);
    return () => { active = false; controller.abort(); clearInterval(timer); window.removeEventListener('focus', refresh); window.removeEventListener('vehicle-requests:changed', refresh); };
  }, [user]);
  const containerRef = useRef<HTMLDivElement>(null);
  const storageKey = `bluemoon_notif_seen_${user?.username ?? 'guest'}`;
  const [seenCount, setSeenCount] = useState<number>(() => {
    const saved = localStorage.getItem(storageKey);
    return saved ? Number(saved) : 0;
  });

  useEffect(() => {
    const saved = localStorage.getItem(storageKey);
    setSeenCount(saved ? Number(saved) : 0);
  }, [storageKey]);

  useEffect(() => {
    if (!user) return;
    if (user.role === 'RESIDENT') {
      billingApi.listMyInvoices().then(setMyInvoices).catch(() => {});
    } else {
      billingApi.listNotifications().then((data) => setLogs(data.slice(0, 5))).catch(() => {});
    }
  }, [user]);

  useEffect(() => {
    function handleClickOutside(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  if (!user) return null;

  const isResident = user.role === 'RESIDENT';
  const totalCount = isResident ? myInvoices.length + vehicleResults.length : logs.length;

  const badgeCount = Math.max(0, totalCount - seenCount);

  const handleToggle = () => {
    const nextOpen = !open;
    setOpen(nextOpen);
    if (nextOpen && totalCount > seenCount) {
      setSeenCount(totalCount);
      localStorage.setItem(storageKey, String(totalCount));
    }
  };

  return (
    <div ref={containerRef} style={{ position: 'relative', display: 'inline-flex', alignItems: 'center' }}>
      <button
        type="button"
        onClick={handleToggle}
        aria-label="Thông báo"
        title="Thông báo"
        style={{
          position: 'relative',
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'center',
          width: '38px',
          height: '38px',
          padding: 0,
          flexShrink: 0,
          borderRadius: '10px',
          border: '1px solid #e2e8f0',
          backgroundColor: '#ffffff',
          color: '#334155',
          cursor: 'pointer',
        }}
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#334155" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" style={{ width: '18px', height: '18px', display: 'block', flexShrink: 0 }}>
          <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.73 21a2 2 0 0 1-3.46 0" />
        </svg>
        {badgeCount > 0 && (
          <span
            style={{
              position: 'absolute',
              top: '-4px',
              right: '-4px',
              minWidth: '18px',
              height: '18px',
              padding: '0 5px',
              borderRadius: '999px',
              backgroundColor: '#dc2626',
              color: '#ffffff',
              fontSize: '11px',
              fontWeight: 700,
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            {badgeCount > 9 ? '9+' : badgeCount}
          </span>
        )}
      </button>

      {open && (
        <div
          style={{
            position: 'absolute',
            top: '46px',
            right: 0,
            width: '320px',
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: '12px',
            boxShadow: '0 10px 25px rgba(15, 23, 42, 0.12)',
            zIndex: 1000,
            overflow: 'hidden',
          }}
        >
          <div style={{ padding: '12px 16px', borderBottom: '1px solid #f1f5f9', fontWeight: 600, fontSize: '14px', color: '#0f172a' }}>
            {isResident ? 'Thông báo của bạn' : 'Thông báo hệ thống'}
          </div>

          <div style={{ maxHeight: '280px', overflowY: 'auto' }}>
            {isResident && vehicleResults.map(result => <Link key={'vehicle-' + result.requestId} to="/my-vehicles" onClick={() => setOpen(false)}
              style={{ display: 'block', padding: '12px 16px', borderBottom: '1px solid #f8fafc', textDecoration: 'none', color: 'inherit', fontSize: '13px' }}>
              <strong>Kết quả yêu cầu phương tiện</strong><div>{result.message}</div>
            </Link>)}
            {isResident ? (
              myInvoices.length === 0 ? (vehicleResults.length ? null : (
                <div style={{ padding: '20px 16px', textAlign: 'center', fontSize: '13px', color: '#64748b' }}>
                  Bạn chưa có thông báo nào.
                </div>
              )) : (
                myInvoices.slice(0, 6).map((inv) => (
                  <Link
                    key={inv.id}
                    to="/my-invoices"
                    onClick={() => setOpen(false)}
                    style={{
                      display: 'block',
                      padding: '12px 16px',
                      borderBottom: '1px solid #f8fafc',
                      textDecoration: 'none',
                      color: 'inherit',
                    }}
                  >
                    <div style={{ fontSize: '13px', fontWeight: 600, color: '#1e293b' }}>{inv.feePeriodName}</div>
                    {inv.status === 'PAID' ? (
                      <div style={{ fontSize: '12px', color: '#059669', marginTop: '2px', fontWeight: 600 }}>
                        Đã thanh toán thành công ({new Intl.NumberFormat('vi-VN').format(inv.paidAmount)} đ)
                      </div>
                    ) : (
                      <div style={{ fontSize: '12px', color: '#dc2626', marginTop: '2px', fontWeight: 600 }}>
                        Cần đóng: {new Intl.NumberFormat('vi-VN').format(inv.totalAmount - inv.paidAmount)} đ
                      </div>
                    )}
                    <div style={{ fontSize: '11px', color: '#64748b', marginTop: '2px' }}>
                      {inv.status === 'PAID' ? `Mã CK: ${inv.paymentCode}` : `Hạn: ${inv.dueDate}`}
                    </div>
                  </Link>
                ))
              )
            ) : logs.length === 0 ? (
              <div style={{ padding: '20px 16px', textAlign: 'center', fontSize: '13px', color: '#64748b' }}>
                Chưa có thông báo nào.
              </div>
            ) : (
              logs.map((log) => (
                <Link
                  key={log.id}
                  to={log.notificationType === 'DONATION_CAMPAIGN' ? '/donation-campaigns' : '/invoices'}
                  onClick={() => setOpen(false)}
                  style={{
                    display: 'block',
                    padding: '10px 16px',
                    borderBottom: '1px solid #f8fafc',
                    textDecoration: 'none',
                    color: 'inherit',
                  }}
                >
                  <div style={{ fontSize: '12px', fontWeight: 600, color: '#1e293b' }}>{log.subject}</div>
                  <div style={{ fontSize: '11px', color: '#64748b', marginTop: '2px' }}>
                    {log.recipientEmail} • {log.status}
                  </div>
                </Link>
              ))
            )}
          </div>

          <Link
            to="/notifications"
            onClick={() => setOpen(false)}
            style={{
              display: 'block',
              textAlign: 'center',
              padding: '10px',
              backgroundColor: '#f8fafc',
              borderTop: '1px solid #e2e8f0',
              fontSize: '13px',
              fontWeight: 600,
              color: '#2563eb',
              textDecoration: 'none',
            }}
          >
            Xem tất cả
          </Link>
        </div>
      )}
    </div>
  );
}
