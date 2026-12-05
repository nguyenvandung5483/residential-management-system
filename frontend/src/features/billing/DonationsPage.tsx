import { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { api } from '../../lib/api';
import { loadAnnouncements, type CommunityAnnouncement } from '../dashboard/CommunityEventsSection';

interface DonationTx {
  id: string;
  campaignId: string;
  amount: number;
  content: string;
  transactionDate: string;
  bankBrandName: string;
}

export function DonationsPage() {
  const [transactions, setTransactions] = useState<DonationTx[]>([]);
  const [campaigns] = useState<CommunityAnnouncement[]>(() =>
    loadAnnouncements().filter((x) => x.category === 'Quyên góp')
  );
  const [selectedCampaignId, setSelectedCampaignId] = useState<string>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadDonations = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api<DonationTx[]>('/donations');
      setTransactions(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không tải được dữ liệu quyên góp');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDonations();
  }, [loadDonations]);

  const filteredTx = selectedCampaignId
    ? transactions.filter((t) => t.campaignId === selectedCampaignId)
    : transactions;

  const totalAmount = filteredTx.reduce((sum, t) => sum + t.amount, 0);

  const getCampaignTitle = (campaignId: string) => {
    const found = campaigns.find((c) => c.id === campaignId);
    return found ? found.title : `Đợt quyên góp #${campaignId}`;
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '12px' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '24px', fontWeight: 700, color: '#0f172a' }}>Thống kê quyên góp</h2>
          <p style={{ margin: '4px 0 0', fontSize: '14px', color: '#64748b' }}>
            Theo dõi tổng số tiền và chi tiết từng giao dịch chuyển khoản ủng hộ qua VietQR / SePay.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={() => void loadDonations()} style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>
          <RefreshCw size={15} />
          Làm mới
        </button>
      </div>

      {error && (
        <div style={{ padding: '12px 16px', borderRadius: '10px', backgroundColor: '#fef2f2', color: '#b91c1c', border: '1px solid #fecaca', fontSize: '14px' }}>
          {error}
        </div>
      )}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '16px' }}>
        <div className="surface-card" style={{ padding: '18px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          <div style={{ fontSize: '12px', fontWeight: 600, color: '#64748b', textTransform: 'uppercase' }}>Tổng tiền nhận được</div>
          <div style={{ marginTop: '6px', fontSize: '24px', fontWeight: 700, color: '#059669' }}>
            {new Intl.NumberFormat('vi-VN').format(totalAmount)} đ
          </div>
        </div>
        <div className="surface-card" style={{ padding: '18px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          <div style={{ fontSize: '12px', fontWeight: 600, color: '#64748b', textTransform: 'uppercase' }}>Số lượt chuyển khoản</div>
          <div style={{ marginTop: '6px', fontSize: '24px', fontWeight: 700, color: '#1d4ed8' }}>{filteredTx.length}</div>
        </div>
        <div className="surface-card" style={{ padding: '18px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          <div style={{ fontSize: '12px', fontWeight: 600, color: '#64748b', textTransform: 'uppercase' }}>Số đợt quyên góp</div>
          <div style={{ marginTop: '6px', fontSize: '24px', fontWeight: 700, color: '#0f172a' }}>{campaigns.length}</div>
        </div>
      </div>

      {campaigns.length > 0 && (
        <div className="surface-card" style={{ padding: '16px 20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
          <h2 style={{ margin: '0 0 12px', fontSize: '16px', fontWeight: 600 }}>Tổng hợp theo từng đợt quyên góp</h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: '12px' }}>
            {campaigns.map((c) => {
              const list = transactions.filter((t) => t.campaignId === c.id);
              const sum = list.reduce((s, t) => s + t.amount, 0);
              return (
                <div key={c.id} style={{ padding: '14px', borderRadius: '10px', border: '1px solid #e2e8f0', backgroundColor: '#f8fafc' }}>
                  <div style={{ fontSize: '14px', fontWeight: 600, color: '#0f172a' }}>{c.title}</div>
                  <div style={{ fontSize: '12px', color: '#64748b', marginTop: '4px' }}>Mã CK: UNG HO {c.id}</div>
                  <div style={{ marginTop: '10px', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <strong style={{ color: '#059669', fontSize: '15px' }}>{new Intl.NumberFormat('vi-VN').format(sum)} đ</strong>
                    <span style={{ fontSize: '12px', color: '#475569' }}>{list.length} lượt ủng hộ</span>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      <div className="surface-card" style={{ padding: '16px 20px', backgroundColor: '#fff', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
        <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: '12px', marginBottom: '14px' }}>
          <h2 style={{ margin: 0, fontSize: '16px', fontWeight: 600 }}>Chi tiết các khoản chuyển khoản</h2>
          <select
            value={selectedCampaignId}
            onChange={(e) => setSelectedCampaignId(e.target.value)}
            style={{ padding: '6px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
          >
            <option value="">Tất cả đợt quyên góp</option>
            {campaigns.map((c) => (
              <option key={c.id} value={c.id}>{c.title}</option>
            ))}
          </select>
        </div>

        <div style={{ overflowX: 'auto' }}>
          <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '14px' }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#64748b', fontSize: '12px', textTransform: 'uppercase' }}>
                <th style={{ padding: '10px 12px' }}>Mã GD</th>
                <th style={{ padding: '10px 12px' }}>Đợt quyên góp</th>
                <th style={{ padding: '10px 12px' }}>Nội dung CK</th>
                <th style={{ padding: '10px 12px' }}>Thời gian</th>
                <th style={{ padding: '10px 12px', textAlign: 'right' }}>Số tiền</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={5} style={{ padding: '24px', textAlign: 'center', color: '#64748b' }}>Đang tải...</td>
                </tr>
              ) : filteredTx.length === 0 ? (
                <tr>
                  <td colSpan={5} style={{ padding: '24px', textAlign: 'center', color: '#64748b' }}>Chưa ghi nhận giao dịch quyên góp nào.</td>
                </tr>
              ) : (
                filteredTx.map((tx) => (
                  <tr key={tx.id} style={{ borderBottom: '1px solid #f1f5f9' }}>
                    <td style={{ padding: '12px', fontFamily: 'monospace', fontSize: '12px', color: '#1d4ed8' }}>{tx.id}</td>
                    <td style={{ padding: '12px', fontWeight: 500 }}>{getCampaignTitle(tx.campaignId)}</td>
                    <td style={{ padding: '12px', color: '#475569' }}>{tx.content}</td>
                    <td style={{ padding: '12px', color: '#64748b', fontSize: '13px' }}>{tx.transactionDate}</td>
                    <td style={{ padding: '12px', textAlign: 'right', fontWeight: 600, color: '#059669' }}>
                      +{new Intl.NumberFormat('vi-VN').format(tx.amount)} đ
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
