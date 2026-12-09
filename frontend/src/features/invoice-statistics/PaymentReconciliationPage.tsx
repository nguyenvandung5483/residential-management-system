import { useAuth } from '../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import { api } from '../../lib/api'
import { exportToExcel, fetchAllPages } from '../../lib/excelExport'
import { PageHeader } from '../../components/ui/PageHeader'
import { ExportExcelButton } from '../../components/ui/ExportExcelButton'
import { ListPageLayout, DataTableCard } from '../../components/ui/ListPageLayout'
import { Table } from '../../components/ui/Table'
import { PageState } from '../../components/ui/PageState'
import { Pagination } from '../../components/ui/Pagination'
import { formatDateTime, formatMoney } from '../../lib/format'

type Row = {
  id: string
  invoiceId: string | null
  channel: string
  providerReference: string | null
  sourceTransactionId: string | null
  eventId: string
  expectedAmount: string | null
  amount: string | null
  currency: string | null
  providerStatus: string | null
  disposition: string
  signatureValid: boolean
  receivedAt: string
}

type Page = {
  items: Row[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export function PaymentReconciliationPage() {
  const { user: exportUser } = useAuth()
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Page | null>(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  const [searchInput, setSearchInput] = useState('')
  const [appliedQuery, setAppliedQuery] = useState('')
  const [signatureFilter, setSignatureFilter] = useState<'ALL' | 'VALID' | 'INVALID'>('ALL')
  const [sortOrder, setSortOrder] = useState<'DESC' | 'ASC'>('DESC')

  useEffect(() => {
    const c = new AbortController()
    api<Page>(`/payment-reconciliation?page=${page}&size=20`, { signal: c.signal })
      .then(setData)
      .catch((e) => {
        if (!c.signal.aborted) {
          setError(e instanceof Error ? e.message : 'Không tải được danh sách đối soát.')
        }
      })
    return () => c.abort()
  }, [page, attempt])

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    setAppliedQuery(searchInput.trim().toLowerCase())
  }

  const handleResetFilters = () => {
    setSearchInput('')
    setAppliedQuery('')
    setSignatureFilter('ALL')
    setSortOrder('DESC')
  }

  const filteredItems = (data?.items ?? [])
    .filter((r) => {
      if (signatureFilter === 'VALID' && !r.signatureValid) return false
      if (signatureFilter === 'INVALID' && r.signatureValid) return false
      if (appliedQuery) {
        const invoice = (r.invoiceId || '').toLowerCase()
        const tx = (r.sourceTransactionId || r.providerReference || '').toLowerCase()
        const disp = (r.disposition || '').toLowerCase()
        if (!invoice.includes(appliedQuery) && !tx.includes(appliedQuery) && !disp.includes(appliedQuery)) {
          return false
        }
      }
      return true
    })
    .sort((a, b) => {
      const ta = new Date(a.receivedAt).getTime()
      const tb = new Date(b.receivedAt).getTime()
      return sortOrder === 'DESC' ? tb - ta : ta - tb
    })

  async function exportExcel() {
    const all = await fetchAllPages<Row>(p => api<Page>(`/payment-reconciliation?page=${p}&size=100`))
    const rows = all
      .filter(r => {
        if (signatureFilter === 'VALID' && !r.signatureValid) return false
        if (signatureFilter === 'INVALID' && r.signatureValid) return false
        if (appliedQuery) {
          const invoice = (r.invoiceId || '').toLowerCase()
          const tx = (r.sourceTransactionId || r.providerReference || '').toLowerCase()
          const disp = (r.disposition || '').toLowerCase()
          if (!invoice.includes(appliedQuery) && !tx.includes(appliedQuery) && !disp.includes(appliedQuery)) {
            return false
          }
        }
        return true
      })
      .sort((a, b) => {
        const ta = new Date(a.receivedAt).getTime()
        const tb = new Date(b.receivedAt).getTime()
        return sortOrder === 'DESC' ? tb - ta : ta - tb
      })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng giao dịch đối soát', value: rows.length }, { label: 'Tổng tiền nhận', value: rows.reduce((sum, row) => sum + Number(row.amount || 0), 0), type: 'money' }, { label: 'Tổng tiền kỳ vọng', value: rows.reduce((sum, row) => sum + Number(row.expectedAmount || 0), 0), type: 'money' }],
      reportTitle: 'Đối soát thanh toán',
      filters: { 'Từ khóa': appliedQuery, 'Chữ ký': signatureFilter === 'VALID' ? 'Hợp lệ' : signatureFilter === 'INVALID' ? 'Không hợp lệ' : 'Tất cả', 'Sắp xếp': sortOrder === 'DESC' ? 'Ngày nhận mới nhất' : 'Ngày nhận cũ nhất' },
      fileName: 'doi-soat-thanh-toan',
      sheetName: 'DoiSoat',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Kênh thanh toán', value: r => r.channel, width: 18 },
        { header: 'Mã giao dịch', value: r => r.sourceTransactionId || r.providerReference || '—', width: 24 },
        { header: 'Số tiền kỳ vọng', value: r => (r.expectedAmount === null ? '—' : Number(r.expectedAmount)), width: 18 },
        { header: 'Số tiền nhận', value: r => (r.amount === null ? '—' : Number(r.amount)), width: 18 },
        { header: 'Kết quả đối soát', value: r => r.disposition, width: 18 },
        { header: 'Chữ ký hợp lệ', value: r => (r.signatureValid ? 'Hợp lệ' : 'Không hợp lệ'), width: 16 },
        { header: 'Thời điểm nhận', value: r => r.receivedAt, width: 20 },
      ],
      rows,
    })
  }

  return (
    <ListPageLayout>
      <PageHeader
        title="Đối soát thanh toán"
        description="Các giao dịch QR sai tiền, trùng, không khớp, đến sau hạn hoặc chữ ký không hợp lệ."
      />

      <DataTableCard
      exportAction={<ExportExcelButton onExport={exportExcel} />}
        title="Giao dịch cần kiểm tra"
        count={data ? filteredItems.length : undefined}
        countLabel="sự kiện"
        toolbar={
        <form
          onSubmit={handleSearchSubmit}
          style={{
            display: 'flex',
            gap: '12px',
            flexWrap: 'wrap',
            alignItems: 'flex-end',
            marginBottom: '16px',
          }}
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', flex: '1 1 240px' }}>
            <label style={{ fontSize: '12px', fontWeight: 600, color: '#475569' }}>Tìm kiếm</label>
            <input
              type="text"
              value={searchInput}
              onChange={(e) => {
                setSearchInput(e.target.value)
                setAppliedQuery(e.target.value.trim().toLowerCase())
              }}
              placeholder="Mã hóa đơn, mã giao dịch hoặc ngoại lệ..."
              style={{
                padding: '8px 12px',
                fontSize: '13px',
                borderRadius: '8px',
                border: '1px solid #cbd5e1',
                outline: 'none',
                width: '100%',
              }}
            />
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', minWidth: '160px' }}>
            <label style={{ fontSize: '12px', fontWeight: 600, color: '#475569' }}>Chữ ký</label>
            <select
              value={signatureFilter}
              onChange={(e) => setSignatureFilter(e.target.value as 'ALL' | 'VALID' | 'INVALID')}
              style={{
                padding: '8px 12px',
                fontSize: '13px',
                borderRadius: '8px',
                border: '1px solid #cbd5e1',
                backgroundColor: '#fff',
                outline: 'none',
              }}
            >
              <option value="ALL">Tất cả chữ ký</option>
              <option value="VALID">Hợp lệ</option>
              <option value="INVALID">Không hợp lệ</option>
            </select>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '6px', minWidth: '140px' }}>
            <label style={{ fontSize: '12px', fontWeight: 600, color: '#475569' }}>Sắp xếp</label>
            <select
              value={sortOrder}
              onChange={(e) => setSortOrder(e.target.value as 'DESC' | 'ASC')}
              style={{
                padding: '8px 12px',
                fontSize: '13px',
                borderRadius: '8px',
                border: '1px solid #cbd5e1',
                backgroundColor: '#fff',
                outline: 'none',
              }}
            >
              <option value="DESC">Mới nhất</option>
              <option value="ASC">Cũ nhất</option>
            </select>
          </div>

          <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            <button type="submit" className="btn btn-primary" style={{ padding: '8px 16px', fontSize: '13px' }}>
              Tìm kiếm
            </button>
            <button
              type="button"
              onClick={handleResetFilters}
              className="btn btn-secondary"
              style={{ padding: '8px 14px', fontSize: '13px' }}
            >
              Xóa bộ lọc
            </button>
          </div>
        </form>
        }
      >


        {error ? (
          <PageState kind="error" title={error} onRetry={() => setAttempt((x) => x + 1)} />
        ) : !data ? (
          <PageState kind="loading" title="Đang tải sự kiện đối soát…" />
        ) : (
          <Table
            caption="Giao dịch cần đối soát"
            rows={filteredItems}
            rowKey={(r) => r.id}
            columns={[
              { key: 'time', title: 'Thời điểm', render: (r) => formatDateTime(r.receivedAt) },
              { key: 'invoice', title: 'Hóa đơn', render: (r) => r.invoiceId || 'Không khớp phiên' },
              { key: 'state', title: 'Ngoại lệ', render: (r) => r.disposition },
              {
                key: 'amount',
                title: 'Tiền nhận / yêu cầu',
                render: (r) => (
                  <>
                    {r.amount ? formatMoney(r.amount) : '—'} /{' '}
                    {r.expectedAmount ? formatMoney(r.expectedAmount) : '—'}
                  </>
                ),
              },
              {
                key: 'transaction',
                title: 'Mã giao dịch',
                render: (r) => r.sourceTransactionId || r.providerReference || '—',
              },
              {
                key: 'signature',
                title: 'Chữ ký',
                render: (r) => (r.signatureValid ? 'Hợp lệ' : 'Không hợp lệ'),
              },
            ]}
          />
        )}
      </DataTableCard>

      {data && data.totalElements > 0 && (
        <Pagination page={page + 1} pageSize={data.size} total={data.totalElements} onPageChange={(n) => setPage(n - 1)} />
      )}
    </ListPageLayout>
  )
}
