import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { api } from '../../../lib/api';

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    if (newPassword.length < 6) {
      setError('Mật khẩu mới phải có ít nhất 6 ký tự.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Mật khẩu xác nhận không khớp.');
      return;
    }
    setBusy(true);
    try {
      await api('/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify({ token, newPassword }),
      });
      setDone(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đặt lại mật khẩu.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <main style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '16px', backgroundColor: '#f8fafc' }}>
      <section className="login-card" style={{ width: '100%', maxWidth: '420px', margin: 0 }}>
        <p className="eyebrow">CỔNG NỘI BỘ BLUEMOON</p>
        <h2>Đặt lại mật khẩu</h2>
        {done ? (
          <div style={{ marginTop: '16px' }}>
            <p className="profile-success">Đổi mật khẩu thành công! Bạn có thể đăng nhập bằng mật khẩu mới.</p>
            <Link to="/login" className="btn btn-primary" style={{ display: 'inline-block', marginTop: '12px', textDecoration: 'none' }}>
              Về trang đăng nhập
            </Link>
          </div>
        ) : !token ? (
          <div style={{ marginTop: '16px' }}>
            <p style={{ color: '#dc2626', fontSize: '14px' }}>Liên kết đặt lại mật khẩu không hợp lệ.</p>
            <Link to="/login" style={{ color: '#2563eb', fontSize: '14px' }}>Quay lại đăng nhập</Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '12px', marginTop: '16px' }}>
            {error && <p style={{ color: '#dc2626', fontSize: '13px', margin: 0 }}>{error}</p>}
            <input
              type="password"
              placeholder="Mật khẩu mới (ít nhất 6 ký tự)"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
              style={{ padding: '10px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
            />
            <input
              type="password"
              placeholder="Xác nhận mật khẩu mới"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
              style={{ padding: '10px 12px', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '14px' }}
            />
            <button type="submit" className="btn btn-primary" disabled={busy}>
              {busy ? 'Đang xử lý...' : 'Xác nhận đổi mật khẩu'}
            </button>
          </form>
        )}
      </section>
    </main>
  );
}
