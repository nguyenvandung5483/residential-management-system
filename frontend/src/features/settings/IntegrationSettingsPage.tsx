import { useEffect, useState, type FormEvent } from 'react'
import { api } from '../../lib/api'
import { Input } from '../../components/ui/Input'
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
    <header><h1>Cấu hình thanh toán & Gmail</h1><p>Quản lý tài khoản nhận chuyển khoản, kết nối dịch vụ thanh toán và Gmail gửi thông báo.</p></header>
    <form onSubmit={save}>
      <fieldset disabled={busy}>
        <legend>Thanh toán chuyển khoản</legend>
        <p>Áp dụng cho QR tạo sau khi lưu. Giao dịch đã ghi nhận giữ nguyên thông tin.</p>
        <div className="integration-settings-grid">
          <label className="ui-field">Nhà cung cấp thanh toán<select className="ui-input" defaultValue="SEPAY" aria-describedby="payment-provider-hint">
            <option value="SEPAY">SePay</option>
          </select><span className="ui-hint" id="payment-provider-hint">Hiện hỗ trợ SePay để tự động ghi nhận giao dịch chuyển khoản.</span></label>
          <Input label="Mã ngân hàng" value={settings.bankId} required maxLength={20} hint="Ví dụ: MB, VCB, BIDV hoặc mã BIN ngân hàng." onChange={event => change('bankId', event.target.value)} />
          <Input label="Số tài khoản nhận tiền" value={settings.accountNo} required inputMode="numeric" pattern="[0-9]{6,30}" onChange={event => change('accountNo', event.target.value)} />
          <Input label="Tên chủ tài khoản" value={settings.accountName} required maxLength={120} onChange={event => change('accountName', event.target.value)} />
          <label className="ui-field">Mẫu QR<select className="ui-input" value={settings.template} onChange={event => change('template', event.target.value)}>
            <option value="compact2">Gọn, có tên tài khoản</option><option value="compact">Gọn</option><option value="qr_only">Chỉ mã QR</option><option value="print">Bản in</option>
          </select></label>
          <Input label="SePay API token" type="password" autoComplete="new-password" value={secrets.sepayApiToken} maxLength={2048} hint={secretHint(settings.sepayApiTokenConfigured)} onChange={event => secret('sepayApiToken', event.target.value)} />
          <Input label="Secret webhook" type="password" autoComplete="new-password" minLength={32} value={secrets.webhookSecret} maxLength={2048} hint={secretHint(settings.webhookSecretConfigured)} onChange={event => secret('webhookSecret', event.target.value)} />
        </div>
      </fieldset>
      <fieldset disabled={busy}>
        <legend>Gmail gửi thông báo</legend>
        <label className="integration-settings-toggle"><input type="checkbox" checked={settings.mailEnabled} onChange={event => change('mailEnabled', event.target.checked)} /> Bật gửi email thông báo</label>
        <div className="integration-settings-grid">
          <Input label="Địa chỉ Gmail gửi đi" type="email" value={settings.mailUsername} required={settings.mailEnabled} maxLength={254} onChange={event => change('mailUsername', event.target.value)} />
          <Input label="Tên người gửi" value={settings.mailFromName} maxLength={120} onChange={event => change('mailFromName', event.target.value)} />
          <Input label="Mật khẩu ứng dụng Gmail" type="password" autoComplete="new-password" value={secrets.mailPassword} maxLength={2048} hint={secretHint(settings.mailPasswordConfigured)} onChange={event => secret('mailPassword', event.target.value)} />
        </div>
        <p className="ui-hint">Dùng mật khẩu ứng dụng Gmail. Kết nối qua smtp.gmail.com:587 với STARTTLS.</p>
      </fieldset>
      {error && <p className="error" role="alert">{error}</p>}
      {success && <p role="status">{success}</p>}
      <Button type="submit" busy={busy} busyLabel="Đang lưu…">Lưu cấu hình</Button>
    </form>
  </div>
}
