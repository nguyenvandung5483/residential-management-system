import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import type { FeePage, FeePeriodType, FeeType, PeriodFeeItem } from '../types'
import { unitLabel } from '../types'
import { parseVietnamesePrice, formatRate } from '../pricing'

export function PeriodPriceEditor({ periodId, periodType = 'MONTHLY_GENERAL', periodName = '', item, configuredIds, onClose, onSaved }: {
  periodId: string; periodType?: FeePeriodType; periodName?: string; item: PeriodFeeItem | null; configuredIds: string[]; onClose: () => void; onSaved: () => void
}) {
  const isSpecial = periodType === 'SPECIAL'
  const [feeId, setFeeId] = useState(item?.feeTypeId || '')
  const [customName, setCustomName] = useState(item?.customName ?? (isSpecial && periodName ? periodName.slice(0, 150) : ''))
  const [price, setPrice] = useState(item?.unitPrice ? formatRate(item.unitPrice) : '')
  const [fees, setFees] = useState<FeeType[]>([])
  const [loading, setLoading] = useState(!item)
  const [loadError, setLoadError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)
  const configuredRef = useRef(configuredIds)
  configuredRef.current = configuredIds
  useEffect(() => {
    if (item) return
    const controller = new AbortController(); setLoading(true); setLoadError('')
    api<FeePage>('/fee-types?active=true&size=100&sort=code,asc', { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        setFees(result.items)
        if (isSpecial) {
          const adhocAvailable = result.items.filter(f => !configuredRef.current.includes(f.id) && (f.code === 'EXTRA_FEE' || f.code === 'MAINTENANCE'))
          const preferred = adhocAvailable.find(f => f.code === 'EXTRA_FEE') || adhocAvailable[0]
          if (preferred) {
            setFeeId(current => current || preferred.id)
            if (preferred.defaultUnitPrice) setPrice(current => current || formatRate(preferred.defaultUnitPrice!))
          }
        }
      })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setLoadError(cause instanceof Error ? cause.message : 'Không tải được loại phí.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [item, attempt, isSpecial])
  const selectedFee = fees.find(fee => fee.id === feeId)
  const isOtherFee = (item?.feeCode || selectedFee?.code) === 'EXTRA_FEE'
  const canName = isSpecial || isOtherFee
  const unit = item?.unit || selectedFee?.unit || (selectedFee?.calculationMethod === 'BY_VEHICLE' ? 'VND/VEHICLE/MONTH' : selectedFee?.calculationMethod === 'BY_HOUSEHOLD' ? 'VND/HOUSEHOLD' : 'VND/M2/MONTH')
  const available = fees.filter(fee => {
    if (configuredIds.includes(fee.id) || fee.calculationMethod === 'BY_METER') return false
    if (isSpecial) return fee.code === 'EXTRA_FEE' || fee.code === 'MAINTENANCE'
    return true
  })
  const ready = !!item || (!loading && !loadError && available.length > 0)
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (pending.current || !ready) return
    const next: Record<string, string> = {}
    if (!item && !available.some(fee => fee.id === feeId)) next.feeTypeId = 'Vui lòng chọn loại phí đang sử dụng.'
    if (canName && customName.trim().length > 150) next.customName = 'Tên khoản thu tối đa 150 ký tự.'
    if (isOtherFee && !customName.trim()) next.customName = 'Vui lòng nhập tên khoản phí cụ thể.'
    const normalized = parseVietnamesePrice(price)
    if (!normalized) next.unitPrice = 'Đơn giá phải dương, tối đa 13 chữ số nguyên và 2 số lẻ.'
    setFields(next); setError('')
    if (Object.keys(next).length) { document.getElementById('period-' + (Object.keys(next)[0] === 'feeTypeId' ? 'fee' : Object.keys(next)[0] === 'customName' ? 'custom-name' : 'price'))?.focus(); return }
    pending.current = true; setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const customPayload = canName ? { customName: customName.trim() || null } : {}
      await api<PeriodFeeItem>(item ? `/fee-periods/${periodId}/items/${item.feeTypeId}` : `/fee-periods/${periodId}/items`, {
        method: item ? 'PUT' : 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(item ? { unitPrice: normalized, ...customPayload } : { feeTypeId: feeId, unitPrice: normalized, ...customPayload }),
      })
      onSaved()
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không lưu được đơn giá.')
    } finally { pending.current = false; setBusy(false) }
  }
  return <Modal open title={item ? 'Chỉnh sửa khoản thu' : (isSpecial ? 'Bổ sung khoản thu đột xuất' : 'Bổ sung khoản phí')} onClose={onClose} busy={busy} initialFocus={firstInput}>
    <form id="period-price-form" onSubmit={submit} noValidate aria-busy={busy}>
      {loading ? <PageState kind="loading" title="Đang tải loại phí…" /> : loadError ? <PageState kind="error" title="Không tải được loại phí" description={loadError} onRetry={() => setAttempt(value => value + 1)} />
        : !ready ? <PageState kind="empty" title="Không có loại phí để thêm" description={isSpecial ? 'Các khoản thu đột xuất cho đợt này đã được cấu hình.' : 'Các loại phí đang sử dụng đã được cấu hình hoặc chưa có loại phí đang sử dụng.'} />
          : <div className="fee-form-fields">
            {item ? <Input label="Loại phí" value={`${item.feeCode} — ${item.feeName}`} readOnly />
              : <div className="ui-field"><label htmlFor="period-fee">Loại phí <span className="ui-required">*</span></label><SelectControl id="period-fee" required value={feeId} disabled={busy} aria-invalid={!!fields.feeTypeId} aria-describedby={fields.feeTypeId ? 'period-fee-error' : undefined}
                onChange={event => { setFeeId(event.target.value); const selected = fees.find(fee => fee.id === event.target.value); setPrice(selected?.defaultUnitPrice ? formatRate(selected.defaultUnitPrice) : ''); setFields(current => ({ ...current, feeTypeId: '' })); setError('') }}>
                <option value="">Chọn loại phí</option>{available.map(fee => <option key={fee.id} value={fee.id}>{fee.code} — {fee.name}</option>)}
              </SelectControl>{fields.feeTypeId && <p id="period-fee-error" role="alert" className="field-error">{fields.feeTypeId}</p>}</div>}
            {canName && (
              <Input id="period-custom-name" label="Tên khoản thu hiển thị trên hóa đơn" required={isOtherFee} maxLength={150} value={customName} disabled={busy} error={fields.customName}
                placeholder="Ví dụ: Thu quỹ sửa thang máy tòa A"
                hint={isOtherFee ? 'Đặt tên cụ thể cho khoản phí trong đợt thu này.' : 'Để trống sẽ lấy theo tên mặc định của loại phí.'}
                onChange={event => { setCustomName(event.target.value); setFields(current => ({ ...current, customName: '' })); setError('') }} />
            )}
            <Input id="period-price" ref={firstInput} label="Đơn giá" inputMode="decimal" autoComplete="off" required maxLength={32} value={price} disabled={busy} error={fields.unitPrice}
              hint="Ví dụ: 200.000 hoặc 5.000,50." endAdornment={<span className="ui-input-adornment">{unitLabel(unit)}</span>} onBlur={() => { const normalized = parseVietnamesePrice(price); if (normalized) setPrice(formatRate(normalized)) }}
              onChange={event => { setPrice(event.target.value); setFields(current => ({ ...current, unitPrice: '' })); setError('') }} />
          </div>}
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>{ready && <Button type="submit" busy={busy}>Lưu đơn giá</Button>}</div>
    </form>
  </Modal>
}
