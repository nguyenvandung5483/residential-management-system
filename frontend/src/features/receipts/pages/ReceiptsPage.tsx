import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, RowActions, SearchInput } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { Pagination } from '../../../components/ui/Pagination'
import { Select } from '../../../components/ui/Select'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Table } from '../../../components/ui/Table'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatDateTime, formatMoney } from '../../../lib/format'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { ReceiptDetailModal } from '../components/ReceiptDetailModal'
import { DonationReceiptsView } from '../components/DonationReceiptsView'
import {
  PAYMENT_METHOD_LABELS,
  PAYMENT_METHOD_TONES,
  paymentChannelLabel,
  RECEIPT_TYPE_LABELS,
  RECEIPT_TYPE_TONES,
} from '../types'
import type { PaymentMethod, ReceiptPage, ReceiptType } from '../types'
import { householdReturnTo } from '../../households/householdNavigation'
import '../receipts.css'

const RECEIPT_TYPES: ReceiptType[] = ['INVOICE', 'DONATION']
const PAYMENT_METHODS: PaymentMethod[] = ['CASH', 'QR']

export function ReceiptsPage() {
  const { user: exportUser } = useAuth()
  const { user } = useAuth()
  const isResident = user?.role === 'RESIDENT'
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const returnTo = householdReturnTo(params.get('returnTo'))
  function closeLinkedReceipt() {
    setDetailId(null)
    if (returnTo) { navigate(returnTo); return }
    setParams(current => { const next = new URLSearchParams(current); next.delete('receiptId'); return next }, { replace: true })
  }

  const q = params.get('q') || ''
  const fromDate = params.get('fromDate') || ''
  const toDate = params.get('toDate') || ''
  const receiptType = params.get('receiptType') || ''
  const householdId = params.get('householdId') || ''
  const donationCampaignId = params.get('donationCampaignId') || ''
  const campaignName = params.get('campaignName') || ''
  const paymentMethod = params.get('paymentMethod') || ''
  const sort = params.get('sort') || 'paidAt,desc'
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0))
  const requestedSize = Number(params.get('size'))
  const size = [5, 10, 20, 50].includes(requestedSize) ? requestedSize : donationCampaignId ? 5 : 20

  const [queryInput, setQueryInput] = useState(q)
  const [dateError, setDateError] = useState('')
  const [data, setData] = useState<ReceiptPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [detailId, setDetailId] = useState<string | null>(/^\d+$/.test(params.get('receiptId') || '') ? params.get('receiptId') : null)

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    if (fromDate && toDate && fromDate > toDate) {
      setDateError('Đến ngày không được nhỏ hơn từ ngày.')
      setLoading(false)
      return
    }
    setDateError('')
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const searchParams = new URLSearchParams({
      q,
      fromDate,
      toDate,
      receiptType,
      householdId,
      donationCampaignId,
      paymentMethod,
      sort,
      page: String(page),
      size: String(size),
    })
    api<ReceiptPage>(`/receipts?${searchParams}`, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) {
          setParams(current => {
            const next = new URLSearchParams(current)
            next.set('page', String(Math.max(0, result.totalPages - 1)))
            return next
          }, { replace: true })
          return
        }
        setData(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được danh sách phiếu thu.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [q, fromDate, toDate, receiptType, householdId, donationCampaignId, paymentMethod, sort, page, size, attempt, setParams])

  function updateFilters(patch: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [k, v] of Object.entries(patch)) {
        if (v) next.set(k, v)
        else next.delete(k)
      }
      if (!('page' in patch)) next.delete('page')
      return next
    })
  }

  function submitFilter(event: FormEvent) {
    event.preventDefault()
    if (fromDate && toDate && fromDate > toDate) {
      setDateError('Đến ngày không được nhỏ hơn từ ngày.')
      return
    }
    setDateError('')
    updateFilters({ q: queryInput.trim(), page: '0' })
  }

  const hasFilters = Boolean(q || fromDate || toDate || receiptType || householdId || donationCampaignId || paymentMethod || sort !== 'paidAt,desc')

  async function exportExcel() {
    const rows = await fetchAllPages<ReceiptPage['items'][number]>(p => {
      const searchParams = new URLSearchParams({
        q,
        fromDate,
        toDate,
        receiptType,
        householdId,
        donationCampaignId,
        paymentMethod,
        sort,
        page: String(p),
        size: '100',
      })
      return api<ReceiptPage>(`/receipts?${searchParams}`)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng phiếu thu', value: rows.length }, { label: 'Tổng tiền thu', value: rows.reduce((sum, row) => sum + Number(row.amount), 0), type: 'money' }, { label: 'Thu bằng tiền mặt', value: rows.filter(row => row.paymentMethod === 'CASH').reduce((sum, row) => sum + Number(row.amount), 0), type: 'money' }, { label: 'Thu qua chuyển khoản', value: rows.filter(row => row.paymentMethod === 'QR').reduce((sum, row) => sum + Number(row.amount), 0), type: 'money' }],
      reportTitle: donationCampaignId ? 'Danh sách lượt ủng hộ' : 'Danh sách phiếu thu',
      filters: { 'Từ khóa': q, 'Từ ngày': fromDate, 'Đến ngày': toDate, 'Loại phiếu': receiptType ? RECEIPT_TYPE_LABELS[receiptType as keyof typeof RECEIPT_TYPE_LABELS] : 'Tất cả', 'Đợt đóng góp': donationCampaignId ? campaignName || rows[0]?.title || 'Đã chọn đợt đóng góp' : '', 'Hộ gia đình': householdId ? rows[0]?.apartmentCode || 'Đã chọn hộ gia đình' : '', 'Phương thức': paymentMethod ? PAYMENT_METHOD_LABELS[paymentMethod as keyof typeof PAYMENT_METHOD_LABELS] : 'Tất cả', 'Sắp xếp': describeExcelSort(sort) },
      fileName: donationCampaignId ? 'Danh_sach_luot_ung_ho' : 'Danh_sach_phieu_thu',
      sheetName: 'PhieuThu',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Mã phiếu thu', value: r => r.receiptCode, width: 20 },
        { header: 'Loại phiếu', value: r => RECEIPT_TYPE_LABELS[r.receiptType], width: 18 },
        { header: 'Nội dung', value: r => r.title, width: 32 },
        { header: 'Căn hộ', value: r => r.apartmentCode, width: 12 },
        { header: 'Người nộp', value: r => r.payerName, width: 24 },
        { header: 'Phương thức', value: r => PAYMENT_METHOD_LABELS[r.paymentMethod], width: 14 },
        { header: 'Kênh thanh toán', value: r => paymentChannelLabel(r.paymentChannel, r.paymentMethod), width: 22 },
        { header: 'Số tiền (VND)', value: r => r.amount, width: 16 },
        { header: 'Thời điểm thu', value: r => r.paidAt, width: 20 },
        { header: 'Người xác nhận', value: r => r.confirmedByName || 'Hệ thống', width: 22 },
        { header: 'Ghi chú', value: r => r.note || '—', width: 28 },
      ],
      rows,
    })
  }

  if (donationCampaignId && !isResident) return <>
    <DonationReceiptsView campaignId={donationCampaignId} campaignName={campaignName} data={data} loading={loading} error={error}
      onRetry={() => setAttempt(n => n + 1)} query={queryInput} setQuery={setQueryInput} fromDate={fromDate} toDate={toDate}
      dateError={dateError} paymentMethod={paymentMethod} sort={sort} page={page} size={size} updateFilters={updateFilters} onView={setDetailId} onExport={exportExcel} />
    {detailId && <ReceiptDetailModal receiptId={detailId} onClose={closeLinkedReceipt} />}
  </>

  return (
    <ListPageLayout className="receipts-list-page">
      <PageHeader
        title={donationCampaignId ? 'Danh sách lượt ủng hộ' : isResident ? 'Phiếu thu của tôi' : 'Phiếu thu'}
        description={
          isResident
            ? 'Tra cứu và in chứng từ thu phí, đóng góp do chính tài khoản của bạn thanh toán.'
            : 'Tra cứu chứng từ bất biến cho các giao dịch thu phí hóa đơn và đóng góp tự nguyện đã hoàn tất.'
        }
      />

      {donationCampaignId && <div className="panel receipt-campaign-context">
        <div><strong>Đợt đóng góp: {campaignName || `#${donationCampaignId}`}</strong>
          <p className="ui-hint">Danh sách các lượt ủng hộ đã xác nhận của đợt này, theo bộ lọc thời gian bên dưới.</p>
        </div>
        <Link className="ui-button ui-button--secondary" to="/statistics/donations">Về thống kê quyên góp</Link>
      </div>}

      <DataTableCard
      
        title={donationCampaignId ? 'Các lượt ủng hộ trong đợt' : 'Danh sách phiếu thu'}
        countLabel="phiếu thu"
        count={!loading && !error && data ? data.totalElements : undefined}
        toolbar={
          <FilterBar onSubmit={submitFilter} noValidate>
            <div className="ui-filter-fields receipts-filter-fields">
              <SearchInput
                id="receipts-search"
                label="Tìm kiếm"
                maxLength={120}
                placeholder={isResident ? 'Mã phiếu, nội dung khoản thu…' : 'Mã phiếu, căn hộ, người nộp, nội dung…'}
                value={queryInput}
                onChange={e => setQueryInput(e.target.value)}
              />
              <Input
                id="receipts-from-date"
                label="Từ ngày"
                type="date"
                value={fromDate}
                onChange={e => updateFilters({ fromDate: e.target.value, page: '0' })}
              />
              <Input
                id="receipts-to-date"
                label="Đến ngày"
                type="date"
                value={toDate}
                error={dateError}
                onChange={e => updateFilters({ toDate: e.target.value, page: '0' })}
              />
              <Select
                id="receipts-type-filter"
                label="Loại phiếu thu"
                value={receiptType}
                onChange={e => updateFilters({ receiptType: e.target.value, page: '0' })}
              >
                <option value="">Tất cả loại phiếu</option>
                {RECEIPT_TYPES.map(t => (
                  <option key={t} value={t}>{RECEIPT_TYPE_LABELS[t]}</option>
                ))}
              </Select>
              <Select
                id="receipts-method-filter"
                label="Phương thức"
                value={paymentMethod}
                onChange={e => updateFilters({ paymentMethod: e.target.value, page: '0' })}
              >
                <option value="">Tất cả phương thức</option>
                {PAYMENT_METHODS.map(m => (
                  <option key={m} value={m}>{PAYMENT_METHOD_LABELS[m]}</option>
                ))}
              </Select>
              <Select
                id="receipts-sort"
                label="Sắp xếp"
                value={sort}
                onChange={e => updateFilters({ sort: e.target.value, page: '0' })}
              >
                <option value="paidAt,desc">Thu gần nhất</option>
                <option value="paidAt,asc">Thu cũ nhất</option>
                <option value="amount,desc">Số tiền giảm dần</option>
                <option value="amount,asc">Số tiền tăng dần</option>
                <option value="receiptCode,asc">Mã phiếu A–Z</option>
              </Select>
            </div>
            <div className="ui-filter-actions">
              <Button type="submit">Tìm kiếm</Button>
              {hasFilters && (
                <ActionButton
                  action="clearFilters"
                  variant="secondary"
                  onClick={() => {
                    setQueryInput('')
                    setDateError('')
                    setParams({})
                  }}
                >
                  Xóa bộ lọc
                </ActionButton>
              )}
            {!isResident && <ExportExcelButton onExport={exportExcel} />}</div>
          </FilterBar>
        }
      >
        <Table
          caption="Danh sách phiếu thu đã xác nhận"
          rows={data?.items || []}
          rowKey={item => item.id}
          loading={loading}
          error={error}
          onRetry={() => setAttempt(n => n + 1)}
          columns={[
            {
              key: 'code',
              title: 'Mã chứng từ',
              render: row => (
                <div>
                  <strong>{row.receiptCode}</strong>
                  <div className="muted receipt-title-hint" title={row.title}>{row.title}</div>
                </div>
              ),
            },
            {
              key: 'type',
              title: 'Loại phiếu',
              render: row => (
                <Badge tone={RECEIPT_TYPE_TONES[row.receiptType]}>
                  {RECEIPT_TYPE_LABELS[row.receiptType]}
                </Badge>
              ),
            },
            {
              key: 'household',
              title: 'Căn hộ & Người nộp',
              render: row => (
                <div>
                  <strong>{row.apartmentCode}</strong>
                  <div className="muted">{row.payerName}</div>
                </div>
              ),
            },
            {
              key: 'method',
              title: 'Phương thức & Xác nhận',
              render: row => (
                <div>
                  <Badge tone={PAYMENT_METHOD_TONES[row.paymentMethod]}>
                    {PAYMENT_METHOD_LABELS[row.paymentMethod]}
                  </Badge>
                  <div className="muted">
                    {row.confirmedByName || paymentChannelLabel(row.paymentChannel, row.paymentMethod)}
                  </div>
                </div>
              ),
            },
            {
              key: 'paidAt',
              title: 'Thời điểm thu',
              render: row => formatDateTime(row.paidAt),
            },
            {
              key: 'amount',
              title: 'Số tiền',
              render: row => <span className="receipt-amount-cell">{formatMoney(row.amount)}</span>,
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: row => (
                <RowActions>
                  <IconButton
                    action="view"
                    label={`Xem và in chứng từ ${row.receiptCode}`}
                    onClick={() => setDetailId(row.id)}
                  />
                </RowActions>
              ),
            },
          ]}
        />

        {!loading && !error && !!data?.totalElements && (
          <Pagination
            page={page + 1}
            pageSize={size}
            total={data.totalElements}
            onPageChange={next => updateFilters({ page: String(next - 1) })}
            sizeControl={
              <div className="ui-field">
                <label htmlFor="receipts-size">Mỗi trang</label>
                <SelectControl
                  id="receipts-size"
                  value={size}
                  onChange={e => updateFilters({ size: e.target.value, page: '0' })}
                >
                  {[10, 20, 50].map(n => (
                    <option key={n} value={n}>{n} phiếu</option>
                  ))}
                </SelectControl>
              </div>
            }
          />
        )}
      </DataTableCard>

      {detailId && (
        <ReceiptDetailModal receiptId={detailId} onClose={closeLinkedReceipt} />
      )}
    </ListPageLayout>
  )
}
