import { useEffect, useState } from 'react';
import { CheckCircle2, Copy, QrCode, X } from 'lucide-react';
import { billingApi, type InvoiceDto, type PaymentQrDto } from './billingApi';

interface QrPaymentModalProps {
  invoice: InvoiceDto;
  onClose: () => void;
  onPaid: (updated: InvoiceDto) => void;
}

export function QrPaymentModal({ invoice, onClose, onPaid }: QrPaymentModalProps) {
  const [qr, setQr] = useState<PaymentQrDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const [isPaid, setIsPaid] = useState(invoice.status === 'PAID');

  useEffect(() => {
    if (invoice.status === 'PAID') {
      setIsPaid(true);
      setLoading(false);
      return;
    }
    let active = true;
    billingApi
      .getPaymentQr(invoice.id)
      .then((data: PaymentQrDto) => {
        if (active) {
          setQr(data);
          setIsPaid(data.status === 'PAID');
        }
      })
      .catch((err: unknown) => {
        if (active) setError(err instanceof Error ? err.message : 'Không tải được mã QR');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [invoice.id]);

  useEffect(() => {
    if (isPaid) return;
    const timer = window.setInterval(async () => {
      try {
        const latest = await billingApi.getInvoice(invoice.id);
        if (latest.status === 'PAID') {
          setIsPaid(true);
          onPaid(latest);
        }
      } catch {
        // ignore transient polling errors
      }
    }, 5000);
    return () => window.clearInterval(timer);
  }, [invoice.id, isPaid, onPaid]);

  const handleCopyCode = async () => {
    if (!qr) return;
    await navigator.clipboard.writeText(qr.paymentCode);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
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
        backgroundColor: 'rgba(15, 23, 42, 0.55)',
        padding: '16px',
      }}
    >
      <div
        className="surface-card"
        style={{
          width: '100%',
          maxWidth: '440px',
          backgroundColor: '#fff',
          borderRadius: '16px',
          padding: '24px',
          boxShadow: '0 20px 25px -5px rgba(0,0,0,0.15)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', borderBottom: '1px solid #e2e8f0', paddingBottom: '12px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <QrCode size={20} color="#2563eb" />
            <h3 style={{ margin: 0, fontSize: '18px', fontWeight: 600 }}>Thanh toán bằng mã QR</h3>
          </div>
          <button type="button" className="btn btn-secondary" onClick={onClose} style={{ padding: '6px' }}>
            <X size={16} />
          </button>
        </div>

        <div style={{ marginTop: '16px' }}>
          {loading ? (
            <p style={{ textAlign: 'center', padding: '32px 0', color: '#64748b' }}>Đang tạo mã QR ngân hàng...</p>
          ) : error ? (
            <div className="alert alert-error">{error}</div>
          ) : isPaid ? (
            <div style={{ textAlign: 'center', padding: '24px 0' }}>
              <CheckCircle2 size={52} color="#10b981" style={{ margin: '0 auto' }} />
              <h4 style={{ marginTop: '12px', fontSize: '18px', color: '#047857' }}>Thanh toán thành công!</h4>
              <p style={{ marginTop: '6px', fontSize: '14px', color: '#475569' }}>
                Hóa đơn <strong>{invoice.paymentCode}</strong> đã được xác nhận. Biên lai đã được gửi qua Gmail.
              </p>
              <button type="button" className="btn btn-primary" onClick={onClose} style={{ marginTop: '16px' }}>
                Đóng
              </button>
            </div>
          ) : qr ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div style={{ display: 'flex', justifyContent: 'center', padding: '12px', background: '#f8fafc', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
                <img src={qr.qrImageUrl} alt="Mã QR chuyển khoản" style={{ width: '230px', height: '230px', objectFit: 'contain' }} />
              </div>

              <div style={{ background: '#f8fafc', borderRadius: '12px', padding: '12px 16px', fontSize: '14px', display: 'flex', flexDirection: 'column', gap: '8px' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span style={{ color: '#64748b' }}>Ngân hàng:</span>
                  <strong>{qr.bankId}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span style={{ color: '#64748b' }}>Số tài khoản:</span>
                  <strong>{qr.accountNo}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span style={{ color: '#64748b' }}>Chủ tài khoản:</span>
                  <strong>{qr.accountName}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span style={{ color: '#64748b' }}>Số tiền:</span>
                  <strong style={{ color: '#dc2626' }}>{new Intl.NumberFormat('vi-VN').format(qr.amount)} đ</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <span style={{ color: '#64748b' }}>Nội dung CK:</span>
                  <button
                    type="button"
                    onClick={handleCopyCode}
                    className="btn btn-secondary"
                    style={{ padding: '4px 10px', fontSize: '12px', fontFamily: 'monospace', display: 'inline-flex', alignItems: 'center', gap: '6px' }}
                  >
                    {qr.paymentCode}
                    <Copy size={13} />
                    {copied ? 'Đã chép' : ''}
                  </button>
                </div>
              </div>

              <p style={{ textAlign: 'center', fontSize: '12px', color: '#64748b', margin: 0 }}>
                Hệ thống tự động kiểm tra giao dịch mỗi 5 giây sau khi bạn chuyển khoản.
              </p>
            </div>
          ) : null}
        </div>
      </div>
    </div>
  );
}
