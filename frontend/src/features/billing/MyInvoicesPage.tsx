import { useCallback, useEffect, useRef, useState } from 'react';
import { QrCode } from 'lucide-react';
import { billingApi, type InvoiceDto } from './billingApi';
import { QrPaymentModal } from './QrPaymentModal';
import { useSearchParams } from 'react-router';
import { Button } from '../../components/ui/Button';
import { isResidentInvoiceOverdue } from '../dashboard/residentOverview';
import './my-invoices.css';

export function MyInvoicesPage() {
  const [params, setParams] = useSearchParams();
  const status = params.get('status') || '';
  const overdue = params.get('overdue') === 'true';
  const invoiceId = params.get('invoiceId') || '';
  const autoPay = params.get('autoPay') === 'true';
  const [invoices, setInvoices] = useState<InvoiceDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedInvoice, setSelectedInvoice] = useState<InvoiceDto | null>(null);
  const [highlightedInvoiceId, setHighlightedInvoiceId] = useState<number | null>(null);
  const handledQuery = useRef('');

  const loadInvoices = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await billingApi.listMyInvoices();
      setInvoices(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không tải được hóa đơn');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadInvoices();
  }, [loadInvoices]);
  useEffect(() => {
    if (!invoiceId) {
      handledQuery.current = '';
      return;
    }
    if (loading || error) return;
    const queryKey = `${invoiceId}:${autoPay}`;
    if (handledQuery.current === queryKey) return;
    const target = invoices.find(invoice => String(invoice.id) === invoiceId || invoice.paymentCode === invoiceId);
    if (!target) return;
    handledQuery.current = queryKey;
    setHighlightedInvoiceId(target.id);
    window.requestAnimationFrame(() => document.getElementById(`invoice-card-${target.id}`)?.scrollIntoView({ behavior: 'smooth', block: 'center' }));
    if (autoPay && target.status !== 'PAID') setSelectedInvoice(target);
    const cleaned = new URLSearchParams(params);
    cleaned.delete('invoiceId');
    cleaned.delete('autoPay');
    setParams(cleaned, { replace: true });
  }, [invoiceId, autoPay, invoices, loading, error, params, setParams]);
  const visibleInvoices = invoices.filter(invoice =>
    (!status || (status === 'UNPAID' ? invoice.status !== 'PAID' : invoice.status === status))
    && (!overdue || isResidentInvoiceOverdue(invoice)));

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      <div>
        <h1 style={{ margin: 0, fontSize: '24px', fontWeight: 700, color: '#0f172a' }}>Hóa đơn của tôi</h1>
        <p style={{ margin: '4px 0 0', fontSize: '14px', color: '#64748b' }}>
          {overdue ? 'Các hóa đơn quá hạn chưa thanh toán của bạn.' : 'Xem chi tiết các khoản phí và quét mã QR để thanh toán trực tuyến.'}
        </p>
      </div>
      {(status || overdue) && <div><Button variant="secondary" onClick={() => setParams({})}>Xem tất cả hóa đơn</Button></div>}

      {error && (
        <div style={{ padding: '12px 16px', borderRadius: '10px', backgroundColor: '#fef2f2', color: '#b91c1c', border: '1px solid #fecaca', fontSize: '14px' }}>
          {error}
        </div>
      )}

      {loading ? (
        <div className="surface-card" style={{ padding: '32px', textAlign: 'center', color: '#64748b', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          Đang tải danh sách hóa đơn...
        </div>
      ) : error ? null : visibleInvoices.length === 0 ? (
        <div className="surface-card" style={{ padding: '32px', textAlign: 'center', color: '#64748b', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          {status || overdue ? 'Không có hóa đơn phù hợp với bộ lọc hiện tại.' : 'Hiện tại hộ gia đình chưa có hóa đơn nào.'}
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(340px, 1fr))', gap: '16px' }}>
          {visibleInvoices.map((inv) => (
            <div id={`invoice-card-${inv.id}`} key={inv.id} className={`surface-card my-invoice-card ${highlightedInvoiceId === inv.id ? 'is-highlighted' : ''}`} style={{ padding: '20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                <div>
                  <span style={{ fontFamily: 'monospace', fontSize: '12px', fontWeight: 600, color: '#2563eb' }}>{inv.paymentCode}</span>
                  <h3 style={{ margin: '4px 0', fontSize: '18px', fontWeight: 600 }}>{inv.feePeriodName}</h3>
                  <p style={{ margin: 0, fontSize: '12px', color: '#64748b' }}>Căn hộ {inv.apartmentCode} • Hạn: {inv.dueDate}</p>
                </div>
                <span
                  style={{
                    padding: '3px 10px',
                    borderRadius: '999px',
                    fontSize: '12px',
                    fontWeight: 500,
                    backgroundColor: inv.status === 'PAID' ? '#d1fae5' : '#fef3c7',
                    color: inv.status === 'PAID' ? '#047857' : '#b45309',
                  }}
                >
                  {inv.status === 'PAID' ? 'Đã thanh toán' : 'Chưa thanh toán'}
                </span>
              </div>

              <div style={{ marginTop: '14px', paddingTop: '12px', borderTop: '1px solid #f1f5f9', display: 'flex', flexDirection: 'column', gap: '6px', fontSize: '14px' }}>
                {inv.items.map((item) => (
                  <div key={item.id} style={{ display: 'flex', justifyContent: 'space-between', color: '#475569' }}>
                    <span>{item.feeName}</span>
                    <span>{new Intl.NumberFormat('vi-VN').format(item.amount)} đ</span>
                  </div>
                ))}
                <div style={{ display: 'flex', justifyContent: 'space-between', paddingTop: '8px', borderTop: '1px solid #f1f5f9', fontWeight: 600 }}>
                  <span>Tổng cộng</span>
                  <span style={{ color: '#dc2626' }}>{new Intl.NumberFormat('vi-VN').format(inv.totalAmount)} đ</span>
                </div>
              </div>

              {inv.status !== 'PAID' && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => setSelectedInvoice(inv)}
                  style={{ marginTop: '16px', width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: '8px' }}
                >
                  <QrCode size={16} />
                  Thanh toán quét mã QR
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      {selectedInvoice && (
        <QrPaymentModal
          invoice={selectedInvoice}
          onClose={() => setSelectedInvoice(null)}
          onPaid={() => void loadInvoices()}
        />
      )}
    </div>
  );
}
