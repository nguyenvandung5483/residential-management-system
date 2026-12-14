import { useEffect, useId, useRef, useState } from 'react'
import { api } from '../../lib/api'
import { formatMoney } from '../../lib/format'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { DataTableCard, FilterBar, SearchInput } from '../../components/ui/ListPageLayout'
import { Modal } from '../../components/ui/Modal'
import { SelectControl } from '../../components/ui/SelectControl'
import { Table } from '../../components/ui/Table'
import '../../components/ui/excel-export.css'
import type { FeePeriod } from '../fees/types'
import { UtilityTierBreakdownModal } from './UtilityTierBreakdownModal'
import type {
  ConfirmUtilityReadingsResponse,
  UtilityPreviewResponse,
  UtilityReadingRow,
  UtilityTierBreakdown,
  UtilityType,
} from './types'
import './utility.css'

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

function fmtNum(v: number | string | null | undefined) {
  if (v === null || v === undefined || v === '') return '—'
  const n = Number(v)
  return Number.isFinite(n) ? n.toLocaleString('vi-VN', { maximumFractionDigits: 2 }) : String(v)
}

export function PeriodUtilityReadingsSection({
  period,
  onSaved,
}: {
  period: FeePeriod
  onSaved: (message: string) => void
}) {
  const [rows, setRows] = useState<UtilityReadingRow[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  const [query, setQuery] = useState('')
  const [typeFilter, setTypeFilter] = useState<'ALL' | UtilityType>('ALL')

  const [downloading, setDownloading] = useState(false)
  const [downloadError, setDownloadError] = useState('')

  const [importOpen, setImportOpen] = useState(false)
  const [fileName, setFileName] = useState('')
  const [previewBusy, setPreviewBusy] = useState(false)
  const [previewError, setPreviewError] = useState('')
  const [preview, setPreview] = useState<UtilityPreviewResponse | null>(null)
  const [confirmBusy, setConfirmBusy] = useState(false)
  const [confirmError, setConfirmError] = useState('')
  const fileInputRef = useRef<HTMLInputElement>(null)
  const fileInputId = useId()

  const [tierModal, setTierModal] = useState<{
    utilityType: UtilityType
    title: string
    breakdown: UtilityTierBreakdown | null
  } | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<UtilityReadingRow[]>(`/fee-periods/${period.id}/utility-readings`, { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) setRows(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được chỉ số điện, nước.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [period.id, attempt])

  async function downloadTemplate() {
    if (downloading) return
    setDownloading(true)
    setDownloadError('')
    try {
      const response = await fetch(`${apiBaseUrl}/fee-periods/${period.id}/utility-readings/template`, {
        credentials: 'include',
      })
      if (!response.ok) {
        const body = await response.json().catch(() => ({})) as { message?: string }
        throw new Error(body.message || 'Không tải được file Excel mẫu.')
      }
      const blob = await response.blob()
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `mau-chi-so-dien-nuoc-ky-${period.displayName.replace('/', '-')}.xlsx`
      document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
    } catch (cause) {
      setDownloadError(cause instanceof Error ? cause.message : 'Không tải được file Excel mẫu.')
    } finally {
      setDownloading(false)
    }
  }

  function openImportModal() {
    setImportOpen(true)
    setFileName('')
    setPreview(null)
    setPreviewError('')
    setConfirmError('')
    if (fileInputRef.current) fileInputRef.current.value = ''
  }

  async function handleFileSelected(file: File | undefined) {
    if (!file) return
    setFileName(file.name)
    setPreview(null)
    setPreviewError('')
    setConfirmError('')
    setPreviewBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const formData = new FormData()
      formData.append('file', file)
      const result = await api<UtilityPreviewResponse>(`/fee-periods/${period.id}/utility-readings/preview`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: formData,
      })
      setPreview(result)
    } catch (cause) {
      setPreviewError(cause instanceof Error ? cause.message : 'Không kiểm tra được file Excel.')
    } finally {
      setPreviewBusy(false)
    }
  }

  async function confirmImport() {
    if (!preview || !preview.valid || preview.errors.length > 0 || confirmBusy) return
    setConfirmBusy(true)
    setConfirmError('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const payload = {
        rows: preview.previewRows.map(r => ({
          apartmentCode: r.apartmentCode,
          electricityPrevious: r.electricityPrevious,
          electricityCurrent: r.electricityCurrent,
          electricityMeterReset: r.electricityMeterReset,
          waterPrevious: r.waterPrevious,
          waterCurrent: r.waterCurrent,
          waterMeterReset: r.waterMeterReset,
          note: r.note,
        })),
      }
      const res = await api<ConfirmUtilityReadingsResponse>(`/fee-periods/${period.id}/utility-readings/confirm`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify(payload),
      })
      setImportOpen(false)
      setAttempt(v => v + 1)
      onSaved(`Đã lưu chỉ số điện/nước cho ${res.savedApartments} căn hộ (tạo mới ${res.createdInvoices}, cập nhật ${res.updatedInvoices} hóa đơn).`)
    } catch (cause) {
      setConfirmError(cause instanceof Error ? cause.message : 'Không lưu được chỉ số điện, nước.')
    } finally {
      setConfirmBusy(false)
    }
  }

  const normalizedQuery = query.trim().toLowerCase()
  const filteredRows = rows.filter(r => {
    if (typeFilter !== 'ALL' && r.utilityType !== typeFilter) return false
    if (!normalizedQuery) return true
    return (
      r.apartmentCode.toLowerCase().includes(normalizedQuery) ||
      (r.headName || '').toLowerCase().includes(normalizedQuery)
    )
  })

  const canImport = period.status === 'OPEN'

  return (
    <div className="utility-section">
      <DataTableCard
        title="Chỉ số Điện – Nước bậc thang trong kỳ"
        count={!loading && !error ? filteredRows.length : undefined}
        countLabel="bản ghi"
        toolbar={
          <div className="utility-toolbar">
            <FilterBar onSubmit={e => e.preventDefault()}>
              <div className="ui-filter-fields utility-filter-fields">
                <SearchInput
                  id="utility-readings-search"
                  label="Tìm căn hộ / chủ hộ"
                  placeholder="Mã căn hoặc tên chủ hộ…"
                  value={query}
                  maxLength={120}
                  onChange={e => setQuery(e.target.value)}
                />
                <div className="ui-field utility-filter-select">
                  <label htmlFor="utility-type-filter">Loại công tơ</label>
                  <SelectControl
                    id="utility-type-filter"
                    value={typeFilter}
                    onChange={e => setTypeFilter(e.target.value as 'ALL' | UtilityType)}
                  >
                    <option value="ALL">Tất cả (Điện & Nước)</option>
                    <option value="ELECTRICITY">Tiền điện (kWh)</option>
                    <option value="WATER">Tiền nước (m³)</option>
                  </SelectControl>
                </div>
              </div>
            </FilterBar>

            <div className="utility-toolbar-actions">
              <Button variant="secondary" busy={downloading} busyLabel="Đang tải…" onClick={() => void downloadTemplate()}>
                <AppIcon name="download" />
                Tải file Excel mẫu
              </Button>
              {canImport && (
                <Button variant="secondary" className="excel-export-button" onClick={openImportModal}>
                  <AppIcon name="excel" strokeWidth={2} />
                  Nhập Excel
                </Button>
              )}
            </div>
          </div>
        }
      >
        {downloadError && (
          <p className="field-error" role="alert" style={{ marginBottom: '12px' }}>
            {downloadError}
          </p>
        )}
        <Table
          caption="Danh sách chỉ số điện, nước đã ghi nhận trong đợt thu"
          rows={filteredRows}
          rowKey={r => r.id}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(v => v + 1)}
          columns={[
            { key: 'apartment', title: 'Căn hộ', render: r => <strong>{r.apartmentCode}</strong> },
            { key: 'head', title: 'Chủ hộ', render: r => r.headName || '—' },
            {
              key: 'type',
              title: 'Dịch vụ',
              render: r => (
                <Badge tone={r.utilityType === 'ELECTRICITY' ? 'warning' : 'info'}>
                  {r.utilityType === 'ELECTRICITY' ? 'Điện (kWh)' : 'Nước (m³)'}
                </Badge>
              ),
            },
            {
              key: 'readings',
              title: 'Chỉ số (Cũ → Mới)',
              render: r => (
                <span>
                  {fmtNum(r.previousReading)} → <strong>{fmtNum(r.currentReading)}</strong>
                  {r.meterReset && (
                    <>
                      {' '}
                      <Badge tone="warning">Thay đồng hồ</Badge>
                    </>
                  )}
                </span>
              ),
            },
            {
              key: 'consumption',
              title: 'Tiêu thụ',
              align: 'right',
              render: r => (
                <strong>
                  {fmtNum(r.consumption)} {r.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                </strong>
              ),
            },
            {
              key: 'amount',
              title: 'Thành tiền',
              align: 'right',
              render: r => (r.totalAmount !== null ? <strong>{formatMoney(r.totalAmount)}</strong> : '—'),
            },
            {
              key: 'invoiceStatus',
              title: 'Hóa đơn',
              render: r =>
                r.invoiceStatus ? (
                  <Badge tone={r.invoiceStatus === 'PAID' ? 'success' : 'warning'}>
                    {r.invoiceStatus === 'PAID' ? 'Đã thanh toán' : 'Chưa thanh toán'}
                  </Badge>
                ) : (
                  '—'
                ),
            },
            {
              key: 'actions',
              title: 'Chi tiết bậc thang',
              render: r => (
                <Button
                  variant="secondary"
                  disabled={!r.breakdown}
                  onClick={() =>
                    setTierModal({
                      utilityType: r.utilityType,
                      title: `${r.utilityType === 'ELECTRICITY' ? 'Tiền điện' : 'Tiền nước'} — Căn ${r.apartmentCode}`,
                      breakdown: r.breakdown,
                    })
                  }
                >
                  <AppIcon name="layers" />
                  Xem bậc thang
                </Button>
              ),
            },
          ]}
        />
      </DataTableCard>

      {importOpen && (
        <Modal
          open={importOpen}
          title={`Nhập chỉ số Điện – Nước (${period.name})`}
          busy={previewBusy || confirmBusy}
          onClose={() => setImportOpen(false)}
        >
          <div className="utility-upload-box">
            <p className="ui-hint" style={{ margin: 0 }}>
              Chọn file <code>.xlsx</code> đúng 9 cột theo mẫu hệ thống. Dữ liệu sẽ được kiểm tra trước khi cập nhật vào hóa đơn.
            </p>
            <div className="utility-upload-row">
              <input
                ref={fileInputRef}
                id={fileInputId}
                type="file"
                accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                className="utility-file-input"
                disabled={previewBusy || confirmBusy}
                onChange={e => void handleFileSelected(e.target.files?.[0])}
              />
              <Button
                variant="secondary"
                disabled={previewBusy || confirmBusy}
                onClick={() => fileInputRef.current?.click()}
              >
                <AppIcon name="upload" />
                {fileName ? 'Chọn file Excel khác' : 'Chọn file Excel (.xlsx)'}
              </Button>
              <span>{fileName || 'Chưa chọn tệp nào'}</span>
            </div>
          </div>

          {previewBusy && <p className="ui-hint">Đang đọc và kiểm tra dữ liệu file Excel…</p>}
          {previewError && (
            <div className="utility-alert utility-alert--error" role="alert">
              {previewError}
            </div>
          )}

          {preview && preview.errors.length > 0 && (
            <div className="utility-alert utility-alert--error" role="alert">
              <h3>
                <AppIcon name="alert" />
                Phát hiện {preview.errors.length} lỗi cần sửa trước khi lưu
              </h3>
              <ul>
                {preview.errors.map((err, idx) => (
                  <li key={`${err.rowNumber}-${idx}`}>{err.message}</li>
                ))}
              </ul>
            </div>
          )}

          {preview && preview.warnings.length > 0 && (
            <div className="utility-alert utility-alert--warning" role="status">
              <h3>
                <AppIcon name="alert" />
                Cảnh báo kiểm tra ({preview.warnings.length})
              </h3>
              <ul>
                {preview.warnings.map((w, idx) => (
                  <li key={`${w.rowNumber}-${idx}`}>{w.message}</li>
                ))}
              </ul>
            </div>
          )}

          {preview && preview.valid && preview.previewRows.length > 0 && (
            <>
              <div className="utility-preview-summary">
                <div className="utility-preview-metric">
                  <span>Số căn hợp lệ</span>
                  <strong>{preview.previewRows.length} căn</strong>
                </div>
                <div className="utility-preview-metric">
                  <span>Tổng tiền điện (gồm VAT)</span>
                  <strong>{formatMoney(preview.totalElectricityAmount)}</strong>
                </div>
                <div className="utility-preview-metric">
                  <span>Tổng tiền nước (gồm BVMT & VAT)</span>
                  <strong>{formatMoney(preview.totalWaterAmount)}</strong>
                </div>
                <div className="utility-preview-metric">
                  <span>Tổng cộng điện + nước</span>
                  <strong>{formatMoney(preview.grandTotalAmount)}</strong>
                </div>
              </div>

              <Table
                caption="Xem trước kết quả tính tiền điện nước"
                rows={preview.previewRows}
                rowKey={r => `${r.rowNumber}-${r.apartmentCode}`}
                columns={[
                  { key: 'apt', title: 'Mã căn', render: r => <strong>{r.apartmentCode}</strong> },
                  { key: 'head', title: 'Chủ hộ', render: r => r.headName || '—' },
                  {
                    key: 'elec',
                    title: 'Điện (Cũ → Mới)',
                    render: r => (
                      <button
                        type="button"
                        className="ui-button ui-button--ghost"
                        style={{ padding: 0, minHeight: 'auto', fontWeight: 500 }}
                        onClick={() =>
                          setTierModal({
                            utilityType: 'ELECTRICITY',
                            title: `Xem trước tiền điện — Căn ${r.apartmentCode}`,
                            breakdown: r.electricityBreakdown,
                          })
                        }
                      >
                        {fmtNum(r.electricityPrevious)} → {fmtNum(r.electricityCurrent)} ({fmtNum(r.electricityConsumption)} kWh)
                      </button>
                    ),
                  },
                  {
                    key: 'elecAmt',
                    title: 'Tiền điện',
                    align: 'right',
                    render: r => formatMoney(r.electricityAmount),
                  },
                  {
                    key: 'water',
                    title: 'Nước (Cũ → Mới)',
                    render: r => (
                      <button
                        type="button"
                        className="ui-button ui-button--ghost"
                        style={{ padding: 0, minHeight: 'auto', fontWeight: 500 }}
                        onClick={() =>
                          setTierModal({
                            utilityType: 'WATER',
                            title: `Xem trước tiền nước — Căn ${r.apartmentCode}`,
                            breakdown: r.waterBreakdown,
                          })
                        }
                      >
                        {fmtNum(r.waterPrevious)} → {fmtNum(r.waterCurrent)} ({fmtNum(r.waterConsumption)} m³)
                      </button>
                    ),
                  },
                  {
                    key: 'waterAmt',
                    title: 'Tiền nước',
                    align: 'right',
                    render: r => formatMoney(r.waterAmount),
                  },
                  {
                    key: 'total',
                    title: 'Tổng cộng',
                    align: 'right',
                    render: r => <strong>{formatMoney(r.totalAmount)}</strong>,
                  },
                ]}
              />
            </>
          )}

          {confirmError && (
            <p className="login-error" role="alert">
              {confirmError}
            </p>
          )}

          <div className="ui-modal-actions">
            <Button variant="secondary" disabled={previewBusy || confirmBusy} onClick={() => setImportOpen(false)}>
              Đóng
            </Button>
            <Button
              disabled={!preview || !preview.valid || preview.errors.length > 0 || preview.previewRows.length === 0 || previewBusy}
              busy={confirmBusy}
              busyLabel="Đang lưu hóa đơn…"
              onClick={() => void confirmImport()}
            >
              <AppIcon name="save" />
              Xác nhận lưu & Cập nhật hóa đơn
            </Button>
          </div>
        </Modal>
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
  )
}
