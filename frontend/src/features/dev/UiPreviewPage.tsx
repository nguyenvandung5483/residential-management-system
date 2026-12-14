import { useState } from 'react'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { ConfirmDialog } from '../../components/ui/Modal'
import { Input } from '../../components/ui/Input'
import { Select } from '../../components/ui/Select'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { PageState } from '../../components/ui/PageState'
import { Table } from '../../components/ui/Table'
import type { TableColumn } from '../../components/ui/Table'
import { formatArea, formatDate, formatDateTime, formatMoney } from '../../lib/format'

const samples = [
  { id: 'sample-1', code: 'MẪU-A101', area: '70.50', amount: '840000', date: '2026-11-14', paid: true },
  { id: 'sample-2', code: 'MẪU-A102', area: '82.25', amount: '987000', date: '2026-11-14', paid: false },
  { id: 'sample-3', code: 'MẪU-B201', area: '60.00', amount: '720000', date: '2026-11-14', paid: true },
  { id: 'sample-4', code: 'MẪU-B202', area: '95.75', amount: '1149000', date: '2026-11-14', paid: false },
  { id: 'sample-5', code: 'MẪU-C301', area: '75.00', amount: '900000', date: '2026-11-14', paid: true },
]
type Row = typeof samples[number]
const columns: TableColumn<Row>[] = [
  { key: 'code', title: 'Mã căn hộ mẫu', render: row => row.code },
  { key: 'area', title: 'Diện tích', align: 'right', render: row => formatArea(row.area) },
  { key: 'amount', title: 'Số tiền mẫu', align: 'right', render: row => formatMoney(row.amount) },
  { key: 'date', title: 'Ngày', render: row => formatDate(row.date) },
  { key: 'status', title: 'Trạng thái mẫu', render: row => <Badge tone={row.paid ? 'success' : 'warning'}>{row.paid ? 'Đã thu' : 'Chưa thu'}</Badge> },
]

export function UiPreviewPage() {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(1)
  const [state, setState] = useState<'ready' | 'loading' | 'empty' | 'error'>('ready')
  const [open, setOpen] = useState(false)
  const [confirmed, setConfirmed] = useState(false)
  const filtered = samples.filter(row => row.code.toLocaleLowerCase('vi').includes(query.toLocaleLowerCase('vi').trim()))
  const rows = state === 'empty' ? [] : filtered
  const pageSize = 2
  return <div className="ui-preview-foundations">
    <PageHeader eyebrow="BlueMoon Modern · UI-1" title="Nền tảng giao diện"
      description="Xem trước màu sắc, biểu mẫu, bảng và hộp thoại dùng chung. Toàn bộ nội dung bên dưới là dữ liệu minh họa."
      actions={<Button variant="secondary" onClick={() => { setQuery(''); setPage(1); setState('ready'); setConfirmed(false) }}>Đặt lại bản xem trước</Button>} />
    <section className="panel" aria-labelledby="foundation-title">
      <h2 id="foundation-title">BlueMoon Modern · Nền tảng</h2>
      <p className="description">Màu sắc, điều khiển và trạng thái dùng chung. Dùng Tab để kiểm tra focus; các thao tác ở đây chỉ thay đổi dữ liệu minh họa.</p>
      <div className="ui-preview-palette">{[
        ['primary', 'Xanh chủ đạo'], ['brand-deep', 'Xanh thương hiệu'], ['canvas', 'Nền trang'],
        ['success', 'Thành công'], ['warning', 'Chờ xử lý'], ['danger', 'Lỗi'],
      ].map(([token, label]) => <div className="ui-preview-swatch" key={token}><i style={{ background: `var(--color-${token})` }} aria-hidden="true" /><strong>{label}</strong><span>{token}</span></div>)}</div>
      <div className="ui-preview-controls">
        <Button onClick={() => { setConfirmed(false); setOpen(true) }}>Thao tác chính</Button>
        <Button variant="secondary" onClick={() => { setQuery(''); setPage(1); setState('ready') }}>Đặt lại bảng mẫu</Button>
        <Button variant="ghost" onClick={() => setState('empty')}>Xem trạng thái trống</Button>
        <Button variant="danger" onClick={() => setState('error')}>Xem trạng thái lỗi</Button>
        <Button disabled>Không khả dụng</Button><Button busy busyLabel="Đang xử lý…">Lưu mẫu</Button>
      </div>
      <div className="ui-preview-controls"><Badge>Trung tính</Badge><Badge tone="success">Đã duyệt</Badge><Badge tone="warning">Chờ duyệt</Badge><Badge tone="danger">Từ chối</Badge></div>
      <div className="ui-preview-fields">
        <Input label="Ô nhập thông thường" required placeholder="Nhập nội dung mẫu" hint="Dấu * là trường bắt buộc. Giữ nhãn rõ ràng ngay cả khi đã nhập." />
        <Input label="Ô nhập có lỗi" defaultValue="Dữ liệu mẫu" error="Thông báo lỗi minh họa theo trường." />
        <Input label="Chỉ đọc" value="Thông tin chỉ đọc" readOnly />
        <Input label="Không khả dụng" value="Thông tin bị khóa" disabled />
        <Select label="Danh sách lựa chọn" hint="Chọn bằng bàn phím hoặc chuột."><option>Chọn nội dung mẫu</option><option>Lựa chọn thứ hai</option></Select>
        <Select label="Lựa chọn có lỗi" error="Vui lòng chọn một nội dung mẫu." required defaultValue=""><option value="">Chưa chọn</option><option value="sample">Lựa chọn mẫu</option></Select>
        <Input label="Ngày mẫu" type="date" defaultValue="2026-12-02" />
      </div>
    </section>
    <section className="panel ui-preview-panel" aria-labelledby="sample-table-title">
      <h2 id="sample-table-title">Bảng và phân trang</h2>
      <div className="ui-preview-toolbar"><Input id="preview-search" type="search" label="Tìm mã căn hộ mẫu" placeholder="Ví dụ: A101" value={query}
        onChange={event => { setQuery(event.target.value); setPage(1) }} />
        <div className="ui-preview-states" role="group" aria-label="Trạng thái bảng">
          {(['ready', 'loading', 'empty', 'error'] as const).map(value => <Button key={value} variant={state === value ? 'primary' : 'secondary'}
            aria-pressed={state === value} onClick={() => { setState(value); setPage(1) }}>{({ ready: 'Có dữ liệu', loading: 'Đang tải', empty: 'Trống', error: 'Lỗi' })[value]}</Button>)}
        </div>
      </div>
      <Table caption="Danh sách căn hộ minh họa" columns={columns} rows={rows.slice((page - 1) * pageSize, page * pageSize)} rowKey={row => row.id}
        loading={state === 'loading'} error={state === 'error' ? 'Đây là lỗi minh họa. Bấm Thử lại để hiển thị lại bảng mẫu.' : undefined}
        onRetry={() => setState('ready')} />
      {rows.length > 0 && state === 'ready' && <Pagination page={page} pageSize={pageSize} total={rows.length} onPageChange={setPage} />}
    </section>
    <div className="dashboard-grid ui-preview-section">
      <section className="panel"><h2>Hộp xác nhận</h2><p className="description">Mở hộp thoại để thử Hủy, Xác nhận, phím Escape và điều hướng bằng Tab.</p>
        <Button onClick={() => { setConfirmed(false); setOpen(true) }}>Mở hộp xác nhận</Button>
        {confirmed && <PageState kind="empty" title="Đã xác nhận thao tác mẫu" description="Không có dữ liệu thực tế nào bị thay đổi." />}
      </section>
      <section className="panel"><h2>Định dạng hiển thị</h2><dl className="account-details">
        <div><dt>Tiền Việt Nam</dt><dd>{formatMoney('840000')}</dd></div><div><dt>Diện tích</dt><dd>{formatArea('70.50')}</dd></div>
        <div><dt>Ngày nghiệp vụ</dt><dd>{formatDate('2026-11-14')}</dd></div><div><dt>Thời điểm (giờ Việt Nam)</dt><dd>{formatDateTime('2026-11-13T18:30:00Z')}</dd></div>
        <div><dt>Chưa có dữ liệu</dt><dd>{formatMoney(null)}</dd></div></dl></section>
    </div>
    <ConfirmDialog open={open} title="Xác nhận thao tác mẫu" description="Đây là thao tác minh họa. Không có khoản thu hoặc dữ liệu căn hộ thực tế nào được lưu."
      onClose={() => setOpen(false)} onConfirm={() => setConfirmed(true)} />
  </div>
}
