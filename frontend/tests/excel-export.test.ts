import assert from 'node:assert/strict'
import test from 'node:test'
import { buildXlsxBytes, describeReportScope, excelFileName, fetchAllPages, fetchAllArrayPages } from '../src/lib/excelExport.ts'

test('buildXlsxBytes generates valid OOXML ZIP with UTF-8 Vietnamese and XML escaping', () => {
  const bytes = buildXlsxBytes({
    sheetName: 'Danh sách: Hộ gia đình*',
    columns: [
      { header: 'Mã căn hộ', value: row => row.code },
      { header: 'Chủ hộ & Thành viên', value: row => row.name },
      { header: 'Số tiền (VND)', value: row => row.amount },
      { header: 'Trạng thái', value: row => row.active },
    ],
    rows: [
      { code: 'A101', name: 'Nguyễn Văn A & <B>', amount: 1500000, active: true },
      { code: '001234', name: 'Trần Thị B', amount: 0, active: false },
    ],
  })

  // PKZIP local header signature 'PK\x03\x04' and central directory EOCD 'PK\x05\x06'
  assert.equal(bytes[0], 0x50)
  assert.equal(bytes[1], 0x4b)
  assert.equal(bytes[2], 0x03)
  assert.equal(bytes[3], 0x04)

  const eocdOffset = bytes.length - 22
  assert.equal(bytes[eocdOffset], 0x50)
  assert.equal(bytes[eocdOffset + 1], 0x4b)
  assert.equal(bytes[eocdOffset + 2], 0x05)
  assert.equal(bytes[eocdOffset + 3], 0x06)

  const xmlText = new TextDecoder('utf-8').decode(bytes)
  assert.ok(xmlText.includes('xl/worksheets/sheet1.xml'))
  assert.ok(xmlText.includes('Nguyễn Văn A &amp; &lt;B&gt;'))
  assert.ok(xmlText.includes('<c r="D9" t="n" s="4"><v>1500000</v></c>'))
  assert.ok(xmlText.includes('<c r="B10" t="inlineStr" s="9"><is><t xml:space="preserve">001234</t></is></c>'))
  assert.ok(xmlText.includes('<c r="E9" t="inlineStr" s="0"><is><t xml:space="preserve">Có</t></is></c>'))
})

test('report includes metadata, one STT column, frozen header, filter and real dates/currency', () => {
  const xml = new TextDecoder().decode(buildXlsxBytes({
    reportTitle: 'Danh sách nhân khẩu', exportedAt: new Date('2026-12-09T18:30:00Z'),
    exportedBy: 'Admin Nguyễn Văn A',
    filters: { 'Từ khóa': 'Nguyễn & An', 'Từ ngày': '2026-01-01', 'Sắp xếp': 'Họ tên tăng dần' },
    columns: [
      { header: 'STT', value: (_row, index) => index + 1 },
      { header: 'CCCD', value: row => row.identity },
      { header: 'Số điện thoại', value: row => row.phone },
      { header: 'Ngày sinh', value: row => row.birthDate },
      { header: 'Số tiền', value: row => row.amount },
    ], rows: [{ identity: '001234567890', phone: '0901234567', birthDate: '2026-01-01', amount: '100000' }],
  }))
  assert.ok(xml.includes('CHUNG CƯ BLUEMOON'))
  assert.ok(xml.includes('Danh sách nhân khẩu'))
  assert.ok(xml.includes('Phạm vi báo cáo: Nhân khẩu khớp từ khóa Nguyễn &amp; An từ ngày 01/01/2026'))
  assert.ok(xml.includes('Người xuất: Admin Nguyễn Văn A'))
  assert.ok(!xml.includes('Điều kiện lọc:'))
  assert.ok(xml.includes('Tổng số bản ghi: 1'))
  assert.ok(xml.includes('ySplit="8" topLeftCell="A9"'))
  assert.ok(xml.includes('<autoFilter ref="A8:E9"/>'))
  assert.ok(xml.includes('<c r="D9" t="n" s="3"><v>46023</v></c>'))
  assert.ok(xml.includes('<c r="E9" t="n" s="4"><v>100000</v></c>'))
  assert.ok(xml.includes('001234567890'))
  assert.ok(xml.includes('0901234567'))
  assert.ok(xml.includes('formatCode="dd/mm/yyyy"'))
  assert.ok(xml.includes('VNĐ'))
})

test('empty report keeps headers, autofilter and zero total; strings never become formulas', () => {
  const empty = new TextDecoder().decode(buildXlsxBytes({ columns: [{ header: 'Tên', value: (row: string) => row }], rows: [] }))
  assert.ok(empty.includes('Tổng số bản ghi: 0'))
  assert.ok(empty.includes('<autoFilter ref="A8:B8"/>'))
  const xml = new TextDecoder().decode(buildXlsxBytes({ columns: [{ header: 'Tên', value: (row: string) => row }], rows: ['=HYPERLINK("https://example.com")'] }))
  assert.ok(!xml.includes('<f>'))
  assert.ok(xml.includes('=HYPERLINK(&quot;https://example.com&quot;)'))
})

test('natural report scopes describe the selected business filters', () => {
  assert.equal(describeReportScope('Danh sách nhân khẩu', { 'Cư trú': 'Đang cư trú', 'Căn hộ': '102' }), 'Nhân khẩu đang cư trú tại căn hộ 102.')
  assert.equal(describeReportScope('Danh sách hóa đơn', { 'Trạng thái': 'Chưa thanh toán', 'Tháng': '12', 'Năm': '2026' }), 'Hóa đơn chưa thanh toán tháng 12/2026.')
})

test('standard layout includes Arial typography, stripes, summary, footer and A4 print settings', () => {
  const xml = new TextDecoder().decode(buildXlsxBytes({ sheetName: "Cư trú 'A'", reportTitle: 'Danh sách nhân khẩu', exportedBy: 'Admin',
    columns: [{ header: 'CCCD', value: row => row.identity }], rows: [{ identity: '001234567890' }, { identity: '009876543210' }],
    summary: [{ label: 'Tổng nhân khẩu', value: 2 }],
  }))
  const order = ['CHUNG CƯ BLUEMOON', 'Danh sách nhân khẩu', 'Ngày xuất:', 'Người xuất:', 'Phạm vi báo cáo:', 'Tổng số bản ghi:']
  for (let index = 1; index < order.length; index++) assert.ok(xml.indexOf(order[index - 1]) < xml.indexOf(order[index]))
  assert.ok(xml.includes('<sz val="14"/>'))
  assert.ok(xml.includes('<sz val="18"/>'))
  assert.ok(xml.includes('name val="Arial"'))
  assert.ok(!xml.includes('Calibri'))
  assert.ok(xml.includes('style="thin"'))
  assert.ok(xml.includes('FFF4F7FC'))
  assert.ok(xml.includes('Tổng nhân khẩu'))
  assert.ok(xml.includes('Được xuất từ hệ thống quản lý chung cư BlueMoon'))
  assert.ok(xml.includes('paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"'))
  assert.ok(xml.includes('name="_xlnm.Print_Titles"'))
  assert.ok(xml.includes('!$8:$8'))
  assert.ok(xml.includes('name="_xlnm.Print_Area"'))
  assert.ok(xml.includes('001234567890'))
  assert.ok(!xml.includes('•••'))
})

test('file names are safe and use the Vietnam export date', () => {
  assert.equal(excelFileName('Danh sách nhân khẩu', new Date('2026-12-09T18:30:00Z')), 'Danh_sach_nhan_khau_2026-12-10.xlsx')
})

test('paged export does not truncate at 50 pages and rejects failed pages', async () => {
  const calls: number[] = []
  const rows = await fetchAllPages(async page => { calls.push(page); return { items: [page], totalPages: 55 } })
  assert.equal(rows.length, 55)
  assert.deepEqual(calls, Array.from({ length: 55 }, (_, index) => index))
  await assert.rejects(fetchAllPages(async page => {
    if (page === 1) throw new Error('Không có quyền truy cập')
    return { items: [page], totalPages: 2 }
  }), /Không có quyền truy cập/)
})

test('legacy request arrays export every page including an exact full final page', async () => {
  const rows = await fetchAllArrayPages(async page => page < 2 ? [page * 2, page * 2 + 1] : [], 2)
  assert.deepEqual(rows, [0, 1, 2, 3])
})
