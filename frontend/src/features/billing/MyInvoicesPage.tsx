import { useCallback, useEffect, useState } from 'react';
import { QrCode } from 'lucide-react';
import { billingApi, type InvoiceDto } from './billingApi';
import { QrPaymentModal } from './QrPaymentModal';
import { useSearchParams } from 'react-router';
import { Button } from '../../components/ui/Button';
import { AppIcon } from '../../components/ui/AppIcon';
import { isResidentInvoiceOverdue } from '../dashboard/residentOverview';
import { UtilityTierBreakdownModal } from '../utility/UtilityTierBreakdownModal';
import type { UtilityTierBreakdown, UtilityType } from '../utility/types';

export function MyInvoicesPage() {
  const [params, setParams] = useSearchParams();
  const status = params.get('status') || '';
  const overdue = params.get('overdue') === 'true';
  const invoiceId = params.get('invoiceId') || '';
  const [invoices, setInvoices] = useState<InvoiceDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedInvoice, setSelectedInvoice] = useState<InvoiceDto | null>(null);
  const [tierModal, setTierModal] = useState<{ utilityType: UtilityType; title: string; breakdown: UtilityTierBreakdown } | null>(null);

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
  const visibleInvoices = invoices.filter(invoice =>
    (!status || (status === 'UNPAID' ? invoice.status !== 'PAID' : invoice.status === status))
    && (!overdue || isResidentInvoiceOverdue(invoice))
    && (!invoiceId || String(invoice.id) === invoiceId));

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      {(status || overdue || invoiceId) && <div><Button variant="secondary" onClick={() => setParams({})}>Xem tất cả hóa đơn</Button></div>}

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
          {status || overdue || invoiceId ? 'Không có hóa đơn phù hợp với bộ lọc hiện tại.' : 'Hiện tại hộ gia đình chưa có hóa đơn nào.'}
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(340px, 1fr))', gap: '16px' }}>
          {visibleInvoices.map((inv) => (
            <div key={inv.id} className="surface-card" style={{ padding: '20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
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
                {inv.items.map((item) => {
                  const isElectricity = item.calculationMethod === 'VND/kWh' || item.feeName.toLowerCase().includes('điện');
                  const unit = item.calculationMethod === 'VND/kWh' ? 'kWh' : item.calculationMethod === 'VND/m3' ? 'm³' : '';
                  return (
                    <div key={item.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px', color: '#475569' }}>
                      <span>
                        {item.feeName}
                        {item.tierBreakdown && (
                          <>
                            {' '}
                            <small style={{ color: '#64748b' }}>({Number(item.quantity).toLocaleString('vi-VN')} {unit})</small>{' '}
                            <button
                              type="button"
                              onClick={() => setTierModal({
                                utilityType: isElectricity ? 'ELECTRICITY' : 'WATER',
                                title: `${item.feeName} — ${inv.feePeriodName}`,
                                breakdown: item.tierBreakdown!,
                              })}
                              style={{
                                border: 'none',
                                background: 'transparent',
                                padding: 0,
                                color: '#2563eb',
                                fontSize: '12px',
                                fontWeight: 600,
                                cursor: 'pointer',
                                textDecoration: 'underline',
                                display: 'inline-flex',
                                alignItems: 'center',
                                gap: '3px',
                              }}
                            >
                              <AppIcon name="layers" />
                              Xem chi tiết bậc thang
                            </button>
                          </>
                        )}
                      </span>
                      <span>{new Intl.NumberFormat('vi-VN').format(item.amount)} đ</span>
                    </div>
                  );
                })}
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

      {tierModal && (
        <UtilityTierBreakdownModal
          open={true}
          utilityType={tierModal.utilityType}
          title={tierModal.title}
          breakdown={tierModal.breakdown}
          onClose={() => setTierModal(null)}
        />
      )}
    </div>
  );
}
