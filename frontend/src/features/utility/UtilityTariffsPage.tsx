import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import { useAuth } from '../auth/hooks/AuthProvider'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Input } from '../../components/ui/Input'
import { DataTableCard, ListPageLayout } from '../../components/ui/ListPageLayout'
import { Modal } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { Table } from '../../components/ui/Table'
import { Toast } from '../../components/ui/Toast'
import type { UtilityTariffGroup, UtilityType } from './types'
import './utility.css'

type EditableTier = {
  fromValue: string
  toValue: string
  unitPrice: string
}

function fmtBound(val: number | null, unit: string) {
  if (val === null) return 'Không giới hạn'
  const u = unit.includes('kWh') ? 'kWh' : 'm³'
  return `${val.toLocaleString('vi-VN', { maximumFractionDigits: 2 })} ${u}`
}

export function UtilityTariffsPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'

  const [groups, setGroups] = useState<UtilityTariffGroup[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [notice, setNotice] = useState('')

  const [editing, setEditing] = useState<UtilityTariffGroup | null>(null)
  const [vatRate, setVatRate] = useState('')
  const [envFeeRate, setEnvFeeRate] = useState('')
  const [tiers, setTiers] = useState<EditableTier[]>([])
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<UtilityTariffGroup[]>('/utility-tariffs', { signal: controller.signal })
      .then(res => {
        if (!controller.signal.aborted) setGroups(res)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được biểu giá điện, nước.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [attempt])

  function openEditor(group: UtilityTariffGroup) {
    setEditing(group)
    setVatRate(String(group.vatRate))
    setEnvFeeRate(String(group.envFeeRate))
    setTiers(
      group.tiers.map(t => ({
        fromValue: String(t.fromValue),
        toValue: t.toValue === null ? '' : String(t.toValue),
        unitPrice: String(t.unitPrice),
      })),
    )
    setFormError('')
  }

  function updateTier(index: number, patch: Partial<EditableTier>) {
    setTiers(current => {
      const next = current.map((row, idx) => (idx === index ? { ...row, ...patch } : { ...row }))
      // Keep contiguous ranges automatically when toValue changes
      if (patch.toValue !== undefined && index + 1 < next.length) {
        next[index + 1].fromValue = patch.toValue
      }
      return next
    })
    setFormError('')
  }

  function addTier() {
    setTiers(current => {
      if (current.length === 0) {
        return [{ fromValue: '0', toValue: '', unitPrice: '2000' }]
      }
      const next = current.map(row => ({ ...row }))
      const last = next[next.length - 1]
      const suggestedCap = String((Number(last.fromValue) || 0) + 50)
      last.toValue = last.toValue.trim() || suggestedCap
      next.push({
        fromValue: last.toValue,
        toValue: '',
        unitPrice: last.unitPrice,
      })
      return next
    })
  }

  function removeTier(index: number) {
    setTiers(current => {
      if (current.length <= 1) return current
      const next = current.filter((_, idx) => idx !== index).map(row => ({ ...row }))
      next[0].fromValue = '0'
      for (let i = 1; i < next.length; i++) {
        next[i].fromValue = next[i - 1].toValue
      }
      next[next.length - 1].toValue = ''
      return next
    })
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!editing || busy) return
    const vat = Number(vatRate)
    const env = Number(envFeeRate)
    if (!Number.isFinite(vat) || vat < 0 || vat > 100) {
      setFormError('Thuế VAT phải từ 0 đến 100%.')
      return
    }
    if (!Number.isFinite(env) || env < 0 || env > 100) {
      setFormError('Phí bảo vệ môi trường phải từ 0 đến 100%.')
      return
    }
    const parsedTiers: { fromValue: number; toValue: number | null; unitPrice: number }[] = []
    for (let i = 0; i < tiers.length; i++) {
      const fromVal = Number(tiers[i].fromValue)
      const isLast = i === tiers.length - 1
      const rawTo = tiers[i].toValue.trim()
      const toVal = rawTo === '' ? null : Number(rawTo)
      const priceVal = Number(tiers[i].unitPrice)
      if (!Number.isFinite(fromVal) || fromVal < 0) {
        setFormError(`Bậc ${i + 1}: mức bắt đầu không hợp lệ.`)
        return
      }
      if (i === 0 && fromVal !== 0) {
        setFormError('Bậc 1 phải bắt đầu từ 0.')
        return
      }
      if (!isLast && (toVal === null || !Number.isFinite(toVal) || toVal <= fromVal)) {
        setFormError(`Bậc ${i + 1}: mức kết thúc phải lớn hơn mức bắt đầu.`)
        return
      }
      if (isLast && toVal !== null) {
        setFormError('Bậc cao nhất phải để trống mức kết thúc (không giới hạn).')
        return
      }
      if (i > 0 && fromVal !== parsedTiers[i - 1].toValue) {
        setFormError(`Bậc ${i + 1}: mức bắt đầu phải nối liền với mức kết thúc của bậc ${i}.`)
        return
      }
      if (!Number.isFinite(priceVal) || priceVal <= 0) {
        setFormError(`Bậc ${i + 1}: đơn giá phải lớn hơn 0.`)
        return
      }
      parsedTiers.push({ fromValue: fromVal, toValue: toVal, unitPrice: priceVal })
    }

    setBusy(true)
    setFormError('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api<UtilityTariffGroup>(`/utility-tariffs/${editing.utilityType as UtilityType}`, {
        method: 'PUT',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({ vatRate: vat, envFeeRate: env, tiers: parsedTiers }),
      })
      setEditing(null)
      setAttempt(v => v + 1)
      setNotice(`Đã cập nhật biểu giá ${editing.label}.`)
    } catch (cause) {
      if (cause instanceof ApiError && Object.keys(cause.fieldErrors).length > 0) {
        setFormError(Object.values(cause.fieldErrors)[0] || cause.message)
      } else {
        setFormError(cause instanceof Error ? cause.message : 'Không cập nhật được biểu giá.')
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <ListPageLayout>
      <PageHeader
        title="Biểu giá Điện & Nước bậc thang"
        description="Thiết lập đơn giá từng bậc, thuế GTGT (VAT) và phí bảo vệ môi trường dùng chung khi nhập chỉ số và lập hóa đơn."
      />

      {loading ? (
        <PageState kind="loading" title="Đang tải biểu giá điện, nước…" />
      ) : error ? (
        <PageState
          kind="error"
          title="Không tải được biểu giá"
          description={error}
          onRetry={() => setAttempt(v => v + 1)}
        />
      ) : (
        <div className="utility-tariffs-grid">
          {groups.map(group => (
            <DataTableCard
              key={group.utilityType}
              title={group.label}
              count={group.tiers.length}
              countLabel="bậc giá"
              toolbar={
                <div className="utility-toolbar">
                  <div className="utility-tariff-meta">
                    <Badge tone={group.utilityType === 'ELECTRICITY' ? 'warning' : 'info'}>
                      <AppIcon name={group.utilityType === 'ELECTRICITY' ? 'electricity' : 'water'} />
                      {group.utilityType === 'ELECTRICITY' ? 'Điện sinh hoạt' : 'Nước sạch'}
                    </Badge>
                    <span>Đơn vị: <strong>{group.unit}</strong></span>
                    <span>VAT: <strong>{group.vatRate}%</strong></span>
                    <span>Phí BVMT: <strong>{group.envFeeRate}%</strong></span>
                    {group.effectiveFrom && <span>Hiệu lực từ: <strong>{formatDate(group.effectiveFrom)}</strong></span>}
                  </div>
                  {isAdmin && (
                    <Button variant="secondary" onClick={() => openEditor(group)}>
                      <AppIcon name="pencil" />
                      Chỉnh sửa biểu giá
                    </Button>
                  )}
                </div>
              }
            >
              <Table
                caption={`Biểu giá bậc thang ${group.label}`}
                rows={group.tiers}
                rowKey={t => String(t.id)}
                columns={[
                  { key: 'tier', title: 'Bậc thang', render: t => <strong>Bậc {t.tierOrder}</strong> },
                  { key: 'from', title: 'Từ mức', render: t => fmtBound(t.fromValue, group.unit) },
                  { key: 'to', title: 'Đến mức', render: t => fmtBound(t.toValue, group.unit) },
                  { key: 'price', title: 'Đơn giá', align: 'right', render: t => <strong>{formatMoney(t.unitPrice)}</strong> },
                ]}
              />
            </DataTableCard>
          ))}
        </div>
      )}

      {editing && (
        <Modal
          open={true}
          title={`Cập nhật biểu giá: ${editing.label}`}
          busy={busy}
          onClose={() => setEditing(null)}
        >
          <form onSubmit={e => void submit(e)} noValidate>
            <div className="utility-tariff-tax-row">
              <Input
                id="tariff-vat"
                label="Thuế GTGT / VAT (%)"
                type="number"
                step="0.01"
                min={0}
                max={100}
                required
                disabled={busy}
                value={vatRate}
                onChange={e => setVatRate(e.target.value)}
              />
              <Input
                id="tariff-env"
                label="Phí BVMT (%)"
                type="number"
                step="0.01"
                min={0}
                max={100}
                required
                disabled={busy}
                value={envFeeRate}
                onChange={e => setEnvFeeRate(e.target.value)}
              />
            </div>

            <div className="utility-tier-editor-list">
              {tiers.map((tier, idx) => {
                const isLast = idx === tiers.length - 1
                return (
                  <div className="utility-tier-editor-row" key={idx}>
                    <div className="utility-tier-label">Bậc {idx + 1}</div>
                    <Input
                      id={`tier-from-${idx}`}
                      label="Từ mức"
                      type="number"
                      step="0.01"
                      min={0}
                      readOnly={idx === 0 || idx > 0}
                      disabled={busy}
                      value={tier.fromValue}
                      onChange={e => updateTier(idx, { fromValue: e.target.value })}
                    />
                    <Input
                      id={`tier-to-${idx}`}
                      label="Đến mức"
                      type="number"
                      step="0.01"
                      min={0}
                      placeholder={isLast ? 'Không giới hạn' : ''}
                      readOnly={isLast}
                      disabled={busy}
                      value={isLast ? '' : tier.toValue}
                      onChange={e => updateTier(idx, { toValue: e.target.value })}
                    />
                    <Input
                      id={`tier-price-${idx}`}
                      label="Đơn giá (VND)"
                      type="number"
                      step="0.01"
                      min={1}
                      required
                      disabled={busy}
                      value={tier.unitPrice}
                      onChange={e => updateTier(idx, { unitPrice: e.target.value })}
                    />
                    <Button
                      variant="secondary"
                      disabled={busy || tiers.length <= 1}
                      onClick={() => removeTier(idx)}
                      aria-label={`Xóa bậc ${idx + 1}`}
                    >
                      <AppIcon name="delete" />
                    </Button>
                  </div>
                )
              })}
            </div>

            <div style={{ marginTop: '12px' }}>
              <Button variant="secondary" disabled={busy} onClick={addTier}>
                <AppIcon name="plus" />
                Thêm bậc giá
              </Button>
            </div>

            {formError && (
              <p className="login-error" role="alert" style={{ marginTop: '12px' }}>
                {formError}
              </p>
            )}

            <div className="ui-modal-actions">
              <Button variant="secondary" disabled={busy} onClick={() => setEditing(null)}>
                Hủy
              </Button>
              <Button type="submit" busy={busy} busyLabel="Đang lưu…">
                <AppIcon name="save" />
                Lưu biểu giá
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {notice && <Toast message={notice} onClose={() => setNotice('')} />}
    </ListPageLayout>
  )
}
