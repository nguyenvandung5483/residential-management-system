import { useCallback, useEffect, useState } from 'react';
import { CheckCircle, Mail, QrCode, RefreshCw } from 'lucide-react';
import { billingApi, type InvoiceDto, type InvoiceStatus, type NotificationLogDto } from './billingApi';
import { QrPaymentModal } from './QrPaymentModal';

export function InvoicesPage() {
  const [invoices, setInvoices] = useState<InvoiceDto[]>([]);
  const [logs, setLogs] = useState<NotificationLogDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<InvoiceStatus | ''>('');
  const [periodIdInput, setPeriodIdInput] = useState('');
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [qrInvoice, setQrInvoice] = useState<InvoiceDto | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [invRes, logRes] = await Promise.all([
        billingApi.listInvoices({ status: statusFilter, page: 0, size: 50 }),
        billingApi.listNotifications(),
      ]);
      setInvoices(invRes.items);
      setLogs(logRes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không tải được danh sách hóa đơn');
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleIssueInvoices = async () => {
    const pid = Number(periodIdInput);
    if (!pid || pid <= 0) {
      setError('Vui lòng nhập ID đợt thu phí hợp lệ');
      return;
    }
    setError(null);
    setMessage(null);
    try {
      const res = await billingApi.issueInvoices(pid);
      setMessage(`Đã phát hành ${res.createdCount} hóa đơn (bỏ qua ${res.skippedCount}), xếp hàng gửi ${res.emailsQueued} Gmail.`);
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Phát hành hóa đơn thất bại');
    }
  };

  const handleConfirmPayment = async (id: number) => {
    setError(null);
    setMessage(null);
    try {
      await billingApi.confirmPayment(id, 'BANK_QR');
      setMessage('Đã xác nhận thanh toán và gửi biên lai qua Gmail.');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Xác nhận thanh toán thất bại');
    }
  };

  const handleSendReminder = async (id: number) => {
    setError(null);
    setMessage(null);
    try {
      await billingApi.sendReminder(id);
      setMessage('Đã gửi email nhắc nhở thanh toán qua Gmail.');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Gửi email nhắc nhở thất bại');
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '16px' }}>
        <div>
          <h1 style={{ margin: 0, fontSize: '24px', fontWeight: 700, color: '#0f172a' }}>Hóa đơn & Thanh toán QR</h1>
          <p style={{ margin: '4px 0 0', fontSize: '14px', color: '#64748b' }}>
            Phát hành hóa đơn theo đợt thu, theo dõi thanh toán chuyển khoản và lịch sử gửi Gmail.
          </p>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
          <input
            type="number"
            min={1}
            placeholder="ID đợt thu..."
            value={periodIdInput}
            onChange={(e) => setPeriodIdInput(e.target.value)}
            style={{ width: '130px', padding: '8px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
          />
          <button type="button" className="btn btn-primary" onClick={handleIssueInvoices}>
            Phát hành hóa đơn & Gửi Gmail
          </button>
          <button type="button" className="btn btn-secondary" onClick={() => void loadData()} style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>
            <RefreshCw size={15} />
            Làm mới
          </button>
        </div>
      </div>

      {message && (
        <div style={{ padding: '12px 16px', borderRadius: '10px', backgroundColor: '#ecfdf5', color: '#047857', border: '1px solid #a7f3d0', fontSize: '14px' }}>
          {message}
        </div>
      )}
      {error && (
        <div style={{ padding: '12px 16px', borderRadius: '10px', backgroundColor: '#fef2f2', color: '#b91c1c', border: '1px solid #fecaca', fontSize: '14px' }}>
          {error}
        </div>
      )}

      <div className="surface-card" style={{ padding: '16px 20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '12px', marginBottom: '16px' }}>
          <label style={{ fontSize: '14px', fontWeight: 500, color: '#334155' }}>Trạng thái:</label>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as InvoiceStatus | '')}
            style={{ padding: '6px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
          >
            <option value="">Tất cả</option>
            <option value="UNPAID">Chưa thanh toán</option>
            <option value="PAID">Đã thanh toán</option>
            <option value="OVERDUE">Quá hạn</option>
          </select>
        </div>

        <div style={{ overflowX: 'auto' }}>
          <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '14px' }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#64748b', fontSize: '12px', textTransform: 'uppercase' }}>
                <th style={{ padding: '10px 12px' }}>Mã CK</th>
                <th style={{ padding: '10px 12px' }}>Căn hộ</th>
                <th style={{ padding: '10px 12px' }}>Đợt thu</th>
                <th style={{ padding: '10px 12px' }}>Chủ hộ / Gmail</th>
                <th style={{ padding: '10px 12px', textAlign: 'right' }}>Tổng tiền</th>
                <th style={{ padding: '10px 12px' }}>Trạng thái</th>
                <th style={{ padding: '10px 12px', textAlign: 'right' }}>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={7} style={{ padding: '24px', textAlign: 'center', color: '#64748b' }}>Đang tải...</td>
                </tr>
              ) : invoices.length === 0 ? (
                <tr>
                  <td colSpan={7} style={{ padding: '24px', textAlign: 'center', color: '#64748b' }}>Chưa có hóa đơn nào.</td>
                </tr>
              ) : (
                invoices.map((inv) => (
                  <tr key={inv.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                    <td style={{ padding: '12px', fontFamily: 'monospace', fontWeight: 600, color: '#1d4ed8' }}>{inv.paymentCode}</td>
                    <td style={{ padding: '12px', fontWeight: 600 }}>{inv.apartmentCode}</td>
                    <td style={{ padding: '12px', color: '#475569' }}>{inv.feePeriodName}</td>
                    <td style={{ padding: '12px' }}>
                      <div style={{ fontWeight: 500 }}>{inv.recipientName}</div>
                      <div style={{ fontSize: '12px', color: '#64748b' }}>{inv.recipientEmail || 'Chưa có email'}</div>
                    </td>
                    <td style={{ padding: '12px', textAlign: 'right', fontWeight: 600 }}>
                      {new Intl.NumberFormat('vi-VN').format(inv.totalAmount)} đ
                    </td>
                    <td style={{ padding: '12px' }}>
                      <span
                        style={{
                          display: 'inline-block',
                          padding: '3px 10px',
                          borderRadius: '999px',
                          fontSize: '12px',
                          fontWeight: 500,
                          backgroundColor: inv.status === 'PAID' ? '#d1fae5' : inv.status === 'OVERDUE' ? '#fee2e2' : '#fef3c7',
                          color: inv.status === 'PAID' ? '#047857' : inv.status === 'OVERDUE' ? '#b91c1c' : '#b45309',
                        }}
                      >
                        {inv.status === 'PAID' ? 'Đã thanh toán' : inv.status === 'OVERDUE' ? 'Quá hạn' : 'Chưa thanh toán'}
                      </span>
                    </td>
                    <td style={{ padding: '12px', textAlign: 'right' }}>
                      <div style={{ display: 'inline-flex', gap: '6px' }}>
                        <button type="button" className="btn btn-secondary" onClick={() => setQrInvoice(inv)} title="Xem mã QR" style={{ padding: '6px 8px' }}>
                          <QrCode size={15} />
                        </button>
                        {inv.status !== 'PAID' && (
                          <>
                            <button type="button" className="btn btn-secondary" onClick={() => void handleSendReminder(inv.id)} title="Gửi Gmail nhắc nợ" style={{ padding: '6px 8px' }}>
                              <Mail size={15} />
                            </button>
                            <button type="button" className="btn btn-primary" onClick={() => void handleConfirmPayment(inv.id)} title="Xác nhận đã thu tiền" style={{ padding: '6px 8px' }}>
                              <CheckCircle size={15} />
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <div className="surface-card" style={{ padding: '16px 20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
        <h2 style={{ margin: '0 0 12px', fontSize: '16px', fontWeight: 600 }}>Lịch sử gửi thông báo Gmail gần đây</h2>
        <div style={{ overflowX: 'auto' }}>
          <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#64748b', fontSize: '12px', textTransform: 'uppercase' }}>
                <th style={{ padding: '8px 10px' }}>Email nhận</th>
                <th style={{ padding: '8px 10px' }}>Loại</th>
                <th style={{ padding: '8px 10px' }}>Tiêu đề</th>
                <th style={{ padding: '8px 10px' }}>Trạng thái</th>
                <th style={{ padding: '8px 10px' }}>Ghi chú</th>
              </tr>
            </thead>
            <tbody>
              {logs.length === 0 ? (
                <tr>
                  <td colSpan={5} style={{ padding: '16px', textAlign: 'center', color: '#64748b' }}>Chưa có log gửi email.</td>
                </tr>
              ) : (
                logs.map((log) => (
                  <tr key={log.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                    <td style={{ padding: '8px 10px' }}>{log.recipientEmail || '-'}</td>
                    <td style={{ padding: '8px 10px', color: '#475569' }}>{log.notificationType}</td>
                    <td style={{ padding: '8px 10px' }}>{log.subject}</td>
                    <td style={{ padding: '8px 10px' }}>
                      <span
                        style={{
                          display: 'inline-block',
                          padding: '2px 8px',
                          borderRadius: '999px',
                          fontSize: '11px',
                          fontWeight: 600,
                          backgroundColor: log.status === 'SENT' ? '#d1fae5' : log.status === 'FAILED' ? '#fee2e2' : '#f1f5f9',
                          color: log.status === 'SENT' ? '#047857' : log.status === 'FAILED' ? '#b91c1c' : '#475569',
                        }}
                      >
                        {log.status}
                      </span>
                    </td>
                    <td style={{ padding: '8px 10px', color: '#64748b' }}>{log.errorMessage || '-'}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {qrInvoice && (
        <QrPaymentModal
          invoice={qrInvoice}
          onClose={() => setQrInvoice(null)}
          onPaid={() => void loadData()}
        />
      )}
    </div>
  );
}
