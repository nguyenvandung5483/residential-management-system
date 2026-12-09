import assert from 'node:assert/strict'
import test from 'node:test'
import { buildXlsxBytes } from '../src/lib/excelExport.ts'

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
  assert.ok(xmlText.includes('<c r="C2" t="n"><v>1500000</v></c>'))
  assert.ok(xmlText.includes('<c r="A3" t="inlineStr"><is><t xml:space="preserve">001234</t></is></c>'))
  assert.ok(xmlText.includes('<c r="D2" t="inlineStr"><is><t xml:space="preserve">Có</t></is></c>'))
})
