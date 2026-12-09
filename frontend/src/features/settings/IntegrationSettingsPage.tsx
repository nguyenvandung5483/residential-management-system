import { useEffect, useState, type FormEvent } from 'react'
import { api } from '../../lib/api'
import { Input } from '../../components/ui/Input'
import { Select } from '../../components/ui/Select'
import { Button } from '../../components/ui/Button'
import { PageState } from '../../components/ui/PageState'
import './settings.css'

type Settings = {
  bankId: string; accountNo: string; accountName: string; template: string
  mailEnabled: boolean; mailUsername: string; mailFromName: string
  sepayApiTokenConfigured: boolean; webhookSecretConfigured: boolean; mailPasswordConfigured: boolean
}
type Secrets = { sepayApiToken: string; webhookSecret: string; mailPassword: string }
const emptySecrets: Secrets = { sepayApiToken: '', webhookSecret: '', mailPassword: '' }

export function IntegrationSettingsPage() {
  const [settings, setSettings] = useState<Settings | null>(null)
  const [secrets, setSecrets] = useState<Secrets>(emptySecrets)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [busy, setBusy] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const [tab, setTab] = useState<'payment' | 'email'>('payment')
  const [guide, setGuide] = useState<'sepay' | 'webhook' | 'gmail' | null>(null)
  const helpBtn = (kind: 'sepay' | 'webhook' | 'gmail') => (
    <button type="button" aria-label="Hướng dẫn lấy mã" onClick={e => { e.preventDefault(); setGuide(kind) }} title="Hướng dẫn lấy mã" style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: '18px', height: '18px', borderRadius: '999px', border: '1px solid #cbd5e1', background: '#f8fafc', color: '#2563eb', fontWeight: 700, fontSize: '11px', cursor: 'pointer', padding: 0 }}>?</button>
  )
  useEffect(() => {
    const controller = new AbortController()
    api<Settings>('/admin/integration-settings', { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) { setSettings(data); setError('') } })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được cấu hình.') })
    return () => controller.abort()
  }, [attempt])

  async function save(event: FormEvent) {
    event.preventDefault()
    if (!settings || busy) return
    setBusy(true); setError(''); setSuccess('')
    const { sepayApiTokenConfigured, webhookSecretConfigured, mailPasswordConfigured, ...values } = settings
    void sepayApiTokenConfigured; void webhookSecretConfigured; void mailPasswordConfigured
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const result = await api<Settings>('/admin/integration-settings', {
        method: 'PUT', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify({ ...values, ...secrets }),
      })
      setSettings(result); setSecrets(emptySecrets)
      setSuccess('Đã lưu cấu hình. Các giao dịch và email tiếp theo sẽ dùng thông tin mới.')
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không lưu được cấu hình.') }
    finally { setBusy(false) }
  }

  if (!settings) return <PageState kind={error ? 'error' : 'loading'} title={error || 'Đang tải cấu hình…'} onRetry={() => setAttempt(value => value + 1)} />
  function change(name: keyof Settings, value: string | boolean) {
    setSettings(current => current ? { ...current, [name]: value } : current)
    setSuccess('')
  }
  function secret(name: keyof Secrets, value: string) {
    setSecrets(current => ({ ...current, [name]: value })); setSuccess('')
  }
  const secretHint = (configured: boolean) => configured ? undefined : 'Chưa được cấu hình.'
  return <div className="integration-settings">
    <header><h1>Cấu hình hệ thống</h1><p>Quản lý tài khoản nhận chuyển khoản, kết nối dịch vụ thanh toán và Gmail gửi thông báo.</p></header>
    <div className="settings-tabs" role="tablist" aria-label="Cấu hình hệ thống">{([{key:'payment',label:'Thanh toán'},{key:'email',label:'Email'}] as const).map((item, index) => <button key={item.key} type="button" role="tab" id={`settings-tab-${item.key}`} aria-selected={tab === item.key} aria-controls={`settings-panel-${item.key}`} tabIndex={tab === item.key ? 0 : -1} onClick={() => setTab(item.key)} onKeyDown={event => { if (['ArrowLeft','ArrowRight','Home','End'].includes(event.key)) { event.preventDefault(); const next = event.key === 'Home' ? 'payment' : event.key === 'End' ? 'email' : index === 0 ? 'email' : 'payment'; setTab(next); document.getElementById(`settings-tab-${next}`)?.focus() } }}>{item.label}</button>)}</div>
    <form onSubmit={save} autoComplete="off" onInvalidCapture={event => { const input = event.target as HTMLInputElement; const panel = input.closest('fieldset'); if (panel?.hidden) { event.preventDefault(); setTab(panel.id.endsWith('payment') ? 'payment' : 'email'); requestAnimationFrame(() => { input.focus(); input.reportValidity() }) } }}>
      <fieldset disabled={busy} id="settings-panel-payment" role="tabpanel" aria-labelledby="settings-tab-payment" hidden={tab !== 'payment'}>
        <legend>Thanh toán chuyển khoản</legend>
        <p>Áp dụng cho QR tạo sau khi lưu. Giao dịch đã ghi nhận giữ nguyên thông tin.</p>
        <div className="integration-settings-grid">
          <Select id="settings-payment-provider" label="Nhà cung cấp thanh toán" defaultValue="SEPAY" hint="Hiện hỗ trợ SePay để tự động ghi nhận giao dịch chuyển khoản.">
            <option value="SEPAY">SePay</option>
          </Select>
          <Input id="settings-bank-id" label="Mã ngân hàng" autoComplete="off" value={settings.bankId ?? ''} required maxLength={20} hint="Ví dụ: MB, VCB, BIDV hoặc mã BIN ngân hàng." onChange={event => change('bankId', event.target.value)} />
          <Input id="settings-account-no" label="Số tài khoản nhận tiền" autoComplete="off" value={settings.accountNo ?? ''} required inputMode="numeric" pattern="[0-9]{6,30}" onChange={event => change('accountNo', event.target.value)} />
          <Input id="settings-account-name" label="Tên chủ tài khoản" autoComplete="off" value={settings.accountName ?? ''} required maxLength={120} onChange={event => change('accountName', event.target.value)} />
          <Select id="settings-qr-template" label="Mẫu QR" value={settings.template ?? 'compact2'} onChange={event => change('template', event.target.value)}>
            <option value="compact2">Gọn, có tên tài khoản</option><option value="compact">Gọn</option><option value="qr_only">Chỉ mã QR</option><option value="print">Bản in</option>
          </Select>
          <Input id="settings-sepay-token" label="SePay API token" labelAction={helpBtn('sepay')} type="password" autoComplete="one-time-code" data-lpignore="true" data-1p-ignore="true" value={secrets.sepayApiToken} maxLength={2048} hint={secretHint(settings.sepayApiTokenConfigured)} onChange={event => secret('sepayApiToken', event.target.value)} />
          <Input id="settings-webhook-secret" label="Secret webhook" labelAction={helpBtn('webhook')} type="password" autoComplete="one-time-code" data-lpignore="true" data-1p-ignore="true" minLength={32} value={secrets.webhookSecret} maxLength={2048} hint={secretHint(settings.webhookSecretConfigured)} onChange={event => secret('webhookSecret', event.target.value)} />
        </div>
      </fieldset>
      <fieldset disabled={busy} id="settings-panel-email" role="tabpanel" aria-labelledby="settings-tab-email" hidden={tab !== 'email'}>
        <legend>Gmail gửi thông báo</legend>
        <label className="integration-settings-toggle"><input type="checkbox" checked={settings.mailEnabled} onChange={event => change('mailEnabled', event.target.checked)} /> Bật gửi email thông báo</label>
        <div className="integration-settings-grid">
          <Input id="settings-mail-username" label="Địa chỉ Gmail gửi đi" type="email" autoComplete="off" value={settings.mailUsername ?? ''} required={settings.mailEnabled} maxLength={254} onChange={event => change('mailUsername', event.target.value)} />
          <Input id="settings-mail-from-name" label="Tên người gửi" autoComplete="off" value={settings.mailFromName ?? ''} maxLength={120} onChange={event => change('mailFromName', event.target.value)} />
          <Input id="settings-mail-password" label="Mật khẩu ứng dụng Gmail" labelAction={helpBtn('gmail')} type="password" autoComplete="one-time-code" data-lpignore="true" data-1p-ignore="true" value={secrets.mailPassword} maxLength={2048} hint={secretHint(settings.mailPasswordConfigured)} onChange={event => secret('mailPassword', event.target.value)} />
        </div>
        <p className="ui-hint">Dùng mật khẩu ứng dụng Gmail. Kết nối qua smtp.gmail.com:587 với STARTTLS.</p>
      </fieldset>
      {error && <p className="error" role="alert">{error}</p>}
      {success && <p role="status">{success}</p>}
      <Button type="submit" busy={busy} busyLabel="Đang lưu…">Lưu cấu hình</Button>
      {guide && (
        <div role="dialog" aria-modal="true" style={{ position: 'fixed', inset: 0, zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: 'rgba(15,23,42,0.5)', padding: '16px' }}>
          <div style={{ width: '100%', maxWidth: '460px', backgroundColor: '#fff', borderRadius: '14px', padding: '22px', boxShadow: '0 20px 25px rgba(0,0,0,0.15)' }}>
            <h3 style={{ margin: '0 0 10px', fontSize: '17px', fontWeight: 700 }}>
              {guide === 'sepay' ? 'Hướng dẫn lấy SePay API Token' : guide === 'webhook' ? 'Hướng dẫn cấu hình Secret Webhook' : 'Hướng dẫn lấy Mật khẩu ứng dụng Gmail'}
            </h3>
            <div style={{ fontSize: '14px', color: '#334155', lineHeight: 1.6 }}>
              {guide === 'sepay' && (
                <ol style={{ paddingLeft: '18px', margin: 0 }}>
                  <li>Truy cập <a href="https://my.sepay.vn" target="_blank" rel="noreferrer">https://my.sepay.vn</a> và đăng nhập.</li>
                  <li>Bấm vào tên tài khoản ở góc trên phải (hoặc nhấn <strong>Ctrl + K</strong> gõ <code>API</code>) → chọn <strong>API Access</strong>.</li>
                  <li>Tạo <strong>API Token</strong> mới rồi copy dán vào ô này (thường gồm <strong>64 ký tự</strong> chữ và số viết liền, vd: <code>LF6O...3ALGOG</code>, không để dư dấu cách).</li>
                </ol>
              )}
              {guide === 'webhook' && (
                <ol style={{ paddingLeft: '18px', margin: 0 }}>
                  <li>Tự đặt một chuỗi bí mật bất kỳ có độ dài <strong>tối thiểu 32 ký tự</strong> (vd: <code>bluemoon_webhook_secret_2026_abcd1234</code> — 37 ký tự).</li>
                  <li>Trên <a href="https://my.sepay.vn" target="_blank" rel="noreferrer">my.sepay.vn</a> → <strong>Tích hợp Webhooks</strong> → nhập URL <code>/api/payments/webhook</code> và header <code>X-Webhook-Secret</code> trùng với chuỗi này.</li>
                </ol>
              )}
              {guide === 'gmail' && (
                <ol style={{ paddingLeft: '18px', margin: 0 }}>
                  <li>Bật <strong>Xác minh 2 bước</strong> tại <a href="https://myaccount.google.com/security" target="_blank" rel="noreferrer">myaccount.google.com/security</a>.</li>
                  <li>Vào <a href="https://myaccount.google.com/apppasswords" target="_blank" rel="noreferrer">myaccount.google.com/apppasswords</a>, nhập tên ứng dụng (vd: <code>BlueMoon</code>) và bấm <strong>Tạo</strong>.</li>
                  <li>Copy chuỗi đúng <strong>16 ký tự</strong> viết liền không dấu cách dán vào ô này (vd: Google hiện <code>abcd efgh ijkl mnop</code> → nhập <code>abcdefghijklmnop</code>).</li>
                </ol>
              )}
            </div>
            <div style={{ marginTop: '16px', textAlign: 'right' }}>
              <Button type="button" onClick={() => setGuide(null)}>Đã hiểu</Button>
            </div>
          </div>
        </div>
      )}
    </form>
  </div>
}
