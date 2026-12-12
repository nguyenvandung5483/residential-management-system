import { useAuth } from '../../auth/hooks/AuthProvider'
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { describeExcelSort, exportToExcel, fetchAllPages } from '../../../lib/excelExport'
import { formatDateTime } from '../../../lib/format'
import { PageHeader } from '../../../components/ui/PageHeader'
import { ExportExcelButton } from '../../../components/ui/ExportExcelButton'
import { ListPageLayout, DataTableCard, FilterBar, SearchInput, RowActions } from '../../../components/ui/ListPageLayout'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Table } from '../../../components/ui/Table'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Pagination } from '../../../components/ui/Pagination'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Modal, ConfirmDialog } from '../../../components/ui/Modal'
import { PageState } from '../../../components/ui/PageState'
import { Toast } from '../../../components/ui/Toast'
import { FeeTypeEditor } from '../components/FeeTypeEditor'
import { feeUnit } from '../types'
import { formatRate } from '../pricing'
import type { FeeType, FeePage } from '../types'
import '../fees.css'

export function FeeTypesPage() {
  const { user: exportUser } = useAuth()
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || ''
  const active = params.get('active') || ''
  const page = Math.max(0, Number(params.get('page')) || 0)
  const requestedSize = Number(params.get('size'))
  const size = [10, 20, 50].includes(requestedSize) ? requestedSize : 20
  const [search, setSearch] = useState(q)
  const [data, setData] = useState<FeePage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [editor, setEditor] = useState<{ fee: FeeType | null } | null>(null)
  const [action, setAction] = useState<FeeType | null>(null)
  const [detailId, setDetailId] = useState<string | null>(null)
  const [detail, setDetail] = useState<FeeType | null>(null)
  const [detailError, setDetailError] = useState('')
  const [detailAttempt, setDetailAttempt] = useState(0)
  const [notice, setNotice] = useState('')
  const detailClose = useRef<HTMLButtonElement>(null)

  useEffect(() => { setSearch(q) }, [q])
  function updateQuery(values: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }
      return next
    })
  }
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError('')
    const query = new URLSearchParams({ q, active, page: String(page), size: String(size), sort: 'code,asc' })
    api<FeePage>('/fee-types?' + query, { signal: controller.signal })
      .then(result => {
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) { updateQuery({ page: String(Math.max(0, result.totalPages - 1)) }); return }
        setData(result)
      })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh mục khoản phí.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, active, page, size, attempt, setParams])

  useEffect(() => {
    setDetail(null); setDetailError('')
    if (!detailId) return
    const controller = new AbortController()
    api<FeeType>(`/fee-types/${detailId}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setDetail(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setDetailError(cause instanceof Error ? cause.message : 'Không tải được chi tiết khoản phí.') })
    return () => controller.abort()
  }, [detailId, detailAttempt])

  function filter(event: FormEvent) { event.preventDefault(); updateQuery({ q: search.trim(), page: '0' }) }
  function saved(fee: FeeType) {
    setNotice(editor?.fee ? `Đã cập nhật ${fee.name}.` : `Đã thêm ${fee.name}.`)
    setEditor(null); setAttempt(value => value + 1)
  }
  async function changeStatus() {
    if (!action) return
    const token = await api<{ headerName: string; token: string }>('/auth/csrf')
    const updated = await api<FeeType>(`/fee-types/${action.id}/status`, {
      method: 'PATCH', headers: { [token.headerName]: token.token }, body: JSON.stringify({ active: !action.active }),
    })
    setNotice(updated.active ? `Đã kích hoạt lại ${updated.name}.` : `Đã ngừng sử dụng ${updated.name}.`)
    setAttempt(value => value + 1)
  }

  async function exportExcel() {
    const rows = await fetchAllPages<FeeType>(p => {
      const query = new URLSearchParams({ q, active, page: String(p), size: '100', sort: 'code,asc' })
      return api<FeePage>('/fee-types?' + query)
    })
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng khoản phí', value: rows.length }, { label: 'Đang sử dụng', value: rows.filter(row => row.active).length }],
      reportTitle: 'Danh mục khoản phí',
      filters: { 'Từ khóa': q, 'Trạng thái': active === 'true' ? 'Đang sử dụng' : active === 'false' ? 'Ngừng sử dụng' : 'Tất cả', 'Sắp xếp': describeExcelSort('code,asc') },
      fileName: 'danh-muc-khoan-phi',
      sheetName: 'KhoanPhi',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Mã loại phí', value: r => r.code, width: 16 },
        { header: 'Tên khoản phí', value: r => r.name, width: 26 },
        { header: 'Mô tả', value: r => r.description || '—', width: 36 },
        { header: 'Đơn vị tính', value: r => feeUnit(r), width: 16 },
        { header: 'Đơn giá mặc định', value: r => r.defaultUnitPrice ? Number(r.defaultUnitPrice) : '—', width: 20 },
        { header: 'Trạng thái', value: r => (r.active ? 'Đang sử dụng' : 'Ngừng sử dụng'), width: 16 },
      ],
      rows,
    })
  }

  return <ListPageLayout className="fees-list-page">
    <PageHeader title="Danh mục khoản phí" description="Quản lý phí dịch vụ và phí quản lý, tính theo diện tích căn hộ mỗi tháng."
      actions={<><Button onClick={() => { setNotice(''); setEditor({ fee: null }) }}><AppIcon name="plus" />Thêm khoản phí</Button></>} />
    <DataTableCard
       title="Danh sách khoản phí" countLabel="loại phí" count={!loading && !error && data ? data.totalElements : undefined}
      toolbar={<FilterBar onSubmit={filter}>
        <div className="ui-filter-fields fees-filter-fields"><SearchInput id="fees-search" label="Tìm khoản phí" value={search} maxLength={120} placeholder="Mã, tên hoặc mô tả khoản phí" onChange={event => setSearch(event.target.value)} />
          <div className="ui-field"><label htmlFor="fees-active">Trạng thái sử dụng</label><SelectControl id="fees-active" value={active} onChange={event => updateQuery({ active: event.target.value, page: '0' })}>
            <option value="">Tất cả trạng thái</option><option value="true">Đang sử dụng</option><option value="false">Ngừng sử dụng</option>
          </SelectControl></div></div>
        <div className="ui-filter-actions"><ActionButton action="search" type="submit">Tìm kiếm</ActionButton><ActionButton action="clearFilters" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton><ExportExcelButton onExport={exportExcel} /></div>
      </FilterBar>}>
      <Table caption="Danh mục khoản phí" rows={data?.items || []} rowKey={fee => fee.id} loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)} columns={[
        { key: 'code', title: 'Mã loại phí', render: fee => <strong>{fee.code}</strong> },
        { key: 'name', title: 'Tên khoản phí', render: fee => fee.name },
        { key: 'description', title: 'Mô tả', render: fee => <span className="fee-description">{fee.description || '—'}</span> },
        { key: 'unit', title: 'Đơn vị tính', render: fee => feeUnit(fee) },
        { key: 'defaultPrice', title: 'Đơn giá mặc định', render: fee => fee.defaultUnitPrice ? formatRate(fee.defaultUnitPrice) : '—' },
        { key: 'active', title: 'Trạng thái sử dụng', render: fee => <Badge tone={fee.active ? 'success' : 'neutral'}>{fee.active ? 'Đang sử dụng' : 'Ngừng sử dụng'}</Badge> },
        { key: 'actions', title: 'Thao tác', render: fee => <RowActions><IconButton action="view" label="Xem chi tiết" onClick={() => setDetailId(fee.id)} /><IconButton action="edit" label="Chỉnh sửa" onClick={() => { setNotice(''); setEditor({ fee }) }} />
          <IconButton action={fee.active ? 'deactivate' : 'activate'} label={fee.active ? 'Ngừng sử dụng' : 'Kích hoạt lại'} onClick={() => { setNotice(''); setAction(fee) }} /></RowActions> },
      ]} />
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={size} total={data.totalElements} onPageChange={next => updateQuery({ page: String(next - 1) })}
        sizeControl={<div className="ui-field"><label htmlFor="fees-size">Mỗi trang</label><SelectControl id="fees-size" value={size} onChange={event => updateQuery({ size: event.target.value, page: '0' })}>
          <option value={10}>10 loại phí</option><option value={20}>20 loại phí</option><option value={50}>50 loại phí</option>
        </SelectControl></div>} />}
    </DataTableCard>
    {editor && <FeeTypeEditor fee={editor.fee} onClose={() => setEditor(null)} onSaved={saved} />}
    <ConfirmDialog open={!!action} title={action?.active ? 'Ngừng sử dụng khoản phí' : 'Kích hoạt lại khoản phí'}
      description={action ? `${action.active ? 'Ngừng sử dụng' : 'Kích hoạt lại'} khoản phí “${action.name}”? Dữ liệu đã lưu được giữ nguyên.` : ''}
      confirmLabel={action?.active ? 'Ngừng sử dụng' : 'Kích hoạt lại'} onClose={() => setAction(null)} onConfirm={changeStatus} />
    {detailId && <Modal open title="Chi tiết khoản phí" onClose={() => setDetailId(null)} initialFocus={detailClose}>
      {detailError ? <PageState kind="error" title="Không tải được khoản phí" description={detailError} onRetry={() => setDetailAttempt(value => value + 1)} />
        : !detail ? <PageState kind="loading" title="Đang tải khoản phí…" /> : <dl className="fee-detail">
          <div><dt>Mã loại phí</dt><dd>{detail.code}</dd></div><div><dt>Tên khoản phí</dt><dd>{detail.name}</dd></div>
          <div><dt>Mô tả</dt><dd>{detail.description || '—'}</dd></div><div><dt>Đơn vị tính</dt><dd>{feeUnit(detail)}</dd></div>
          <div><dt>Trạng thái sử dụng</dt><dd><Badge tone={detail.active ? 'success' : 'neutral'}>{detail.active ? 'Đang sử dụng' : 'Ngừng sử dụng'}</Badge></dd></div>
          <div><dt>Ngày tạo</dt><dd>{formatDateTime(detail.createdAt)}</dd></div><div><dt>Cập nhật lần cuối</dt><dd>{formatDateTime(detail.updatedAt)}</dd></div>
        </dl>}
      <div className="ui-modal-actions"><Button ref={detailClose} variant="secondary" onClick={() => setDetailId(null)}>Đóng</Button></div>
    </Modal>}
    {notice && <Toast key={notice} message={notice} onClose={() => setNotice('')} />}
  </ListPageLayout>
}
