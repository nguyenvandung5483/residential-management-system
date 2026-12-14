export type ExcelColumn<T> = {
  header: string
  value: (row: T, index: number) => string | number | boolean | null | undefined
  width?: number
  type?: 'text' | 'number' | 'date' | 'money'
}

export type ExcelOptions<T> = {
  fileName?: string
  sheetName?: string
  reportTitle?: string
  filters?: Record<string, string | number | boolean | null | undefined>
  exportedAt?: Date
  exportedBy?: string
  scope?: string
  summary?: { label: string; value: string | number; type?: 'money' | 'number' }[]
  columns: ExcelColumn<T>[]
  rows: T[]
}

const HEADER_ROW = 8
const MAX_DATA_ROWS = 1048500

export function describeReportScope(title: string, filters: NonNullable<ExcelOptions<unknown>['filters']>): string {
  const topic = title.replace(/^(Danh sách|Danh mục|Thống kê|Lịch sử)\s+/i, '')
  const clauses: string[] = []
  const active = Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined && value !== 'Tất cả')
  const date = (value: unknown) => String(value).replace(/^(\d{4})-(\d{2})-(\d{2})$/, '$3/$2/$1')
  const state = active.find(([label]) => ['Cư trú', 'Trạng thái', 'Tình trạng'].includes(label))
  let scope = topic.charAt(0).toUpperCase() + topic.slice(1)
  if (state) scope += ` ${String(state[1]).toLocaleLowerCase('vi-VN')}`
  const month = filters['Tháng'], year = filters['Năm']
  if (month && year && year !== 'Tất cả') scope += ` tháng ${month}/${year}`
  else if (year && year !== 'Tất cả') scope += ` năm ${year}`
  for (const [label, value] of active) {
    if (['Cư trú', 'Trạng thái', 'Tình trạng', 'Tháng', 'Năm', 'Từ ngày', 'Đến ngày', 'Sắp xếp'].includes(label)) continue
    const phrases: Record<string, string> = {
      'Căn hộ': 'tại căn hộ', 'Hộ gia đình': 'thuộc hộ gia đình', 'Đợt thu': 'thuộc đợt thu',
      'Đợt đóng góp': 'thuộc chương trình', 'Loại đăng ký': 'có loại đăng ký', 'Loại biến động': 'có loại biến động',
      'Loại yêu cầu': 'có loại yêu cầu', 'Loại phiếu': 'có loại phiếu', 'Phương thức': 'thanh toán bằng',
      'Vai trò': 'có vai trò', 'Chữ ký': 'có chữ ký', 'Từ khóa': 'khớp từ khóa', 'Tầng': 'tại tầng',
      'Hiệu lực tại ngày': 'có hiệu lực tại ngày',
    }
    scope += ` ${phrases[label] ?? label.toLocaleLowerCase('vi-VN')} ${date(value)}`
  }
  const from = filters['Từ ngày'], to = filters['Đến ngày']
  if (from && from !== 'Từ trước đến nay') scope += ` từ ngày ${date(from)}`
  if (to && to !== 'Không giới hạn') scope += ` đến ngày ${date(to)}`
  if (!active.some(([label]) => label !== 'Sắp xếp')) scope = `Toàn bộ ${scope.charAt(0).toLowerCase() + scope.slice(1)}`
  clauses.push(scope)
  if (filters['Sắp xếp']) clauses.push(`Sắp xếp theo ${String(filters['Sắp xếp']).replace(/^Thứ tự mặc định của /, '').toLocaleLowerCase('vi-VN')}`)
  return clauses.join('. ') + '.'
}

function vietnamDate(date: Date) {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(date)
}

export function describeExcelSort(sort: string): string {
  const [field, direction] = sort.split(',')
  const fields: Record<string, string> = {
    code: 'Mã', floor: 'Tầng', area: 'Diện tích', createdAt: 'Ngày tạo', fullName: 'Họ và tên',
    moveInDate: 'Ngày chuyển vào', year: 'Năm', month: 'Tháng', name: 'Tên', username: 'Tên đăng nhập',
    paidAt: 'Thời điểm thu', amount: 'Số tiền', effectiveDate: 'Ngày hiệu lực', recordedAt: 'Ngày ghi nhận',
    dueDate: 'Hạn thanh toán', status: 'Trạng thái', role: 'Vai trò', birthDate: 'Ngày sinh',
  }
  return `${fields[field] ?? field} ${direction?.toLowerCase() === 'asc' ? 'tăng dần' : 'giảm dần'}`
}

export async function fetchAllArrayPages<T>(loadPage: (page: number) => Promise<T[]>, pageSize: number): Promise<T[]> {
  const rows: T[] = []
  for (let page = 0; ; page++) {
    const result = await loadPage(page)
    rows.push(...result)
    if (rows.length > MAX_DATA_ROWS) throw new Error('Dữ liệu vượt giới hạn số hàng của một trang tính Excel.')
    if (result.length < pageSize) return rows
  }
}

export function excelFileName(base: string, date = new Date()): string {
  const name = base.replace(/\.xlsx$/i, '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[đĐ]/g, 'd')
    .replace(/[^a-zA-Z0-9]+/g, '_').replace(/^_|_$/g, '') || 'Bao_cao'
  return `${name}_${vietnamDate(date)}.xlsx`
}

function columnType<T>(column: ExcelColumn<T>): NonNullable<ExcelColumn<T>['type']> {
  if (column.type) return column.type
  if (/CCCD|điện thoại|căn hộ|^Mã|^Căn hộ$/i.test(column.header)) return 'text'
  if (/tiền|VND|VNĐ|đ\/m²/i.test(column.header)) return 'money'
  if (/ngày|thời điểm|hạn thanh toán/i.test(column.header)) return 'date'
  return 'number'
}

function dateSerial(value: string): number | null {
  if (!value || value === '—') return null
  let iso: string
  const localized = value.match(/(\d{2})\/(\d{2})\/(\d{4})/)
  if (localized) iso = `${localized[3]}-${localized[2]}-${localized[1]}`
  else if (/^\d{4}-\d{2}-\d{2}$/.test(value)) iso = value
  else {
    const instant = new Date(value)
    if (!Number.isFinite(instant.getTime())) return null
    iso = vietnamDate(instant)
  }
  const millis = Date.parse(`${iso}T00:00:00Z`)
  return Number.isFinite(millis) ? millis / 86400000 + 25569 : null
}

const CRC_TABLE = (() => {
  const table = new Uint32Array(256)
  for (let n = 0; n < 256; n += 1) {
    let c = n
    for (let k = 0; k < 8; k += 1) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1)
    }
    table[n] = c >>> 0
  }
  return table
})()

function crc32(bytes: Uint8Array): number {
  let crc = 0xffffffff
  for (let i = 0; i < bytes.length; i += 1) {
    crc = CRC_TABLE[(crc ^ bytes[i]) & 0xff] ^ (crc >>> 8)
  }
  return (crc ^ 0xffffffff) >>> 0
}

function escapeXml(raw: string): string {
  let cleaned = ''
  for (let i = 0; i < raw.length; i += 1) {
    const code = raw.charCodeAt(i)
    // Strip XML 1.0 disallowed control characters except tab, LF, CR
    if (code === 0x09 || code === 0x0a || code === 0x0d || code >= 0x20) {
      cleaned += raw[i]
    }
  }
  return cleaned
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;')
}

function columnLetters(indexZeroBased: number): string {
  let n = indexZeroBased + 1
  let result = ''
  while (n > 0) {
    const rem = (n - 1) % 26
    result = String.fromCharCode(65 + rem) + result
    n = Math.floor((n - 1) / 26)
  }
  return result
}

function sanitizeSheetName(name: string): string {
  const stripped = name.replace(/[\\/*?:[\]]/g, ' ').trim() || 'DanhSach'
  return stripped.slice(0, 31)
}

function buildWorksheetXml<T>(options: ExcelOptions<T>): string {
  const rows = options.rows
  const columns: ExcelColumn<T>[] = options.columns.some(column => column.header === 'STT') ? options.columns : [
    { header: 'STT', value: (_row, index) => index + 1, width: 8 }, ...options.columns,
  ]
  if (!columns.length || rows.length > MAX_DATA_ROWS) throw new Error('Dữ liệu vượt giới hạn số hàng của một trang tính Excel.')
  const headerRow = HEADER_ROW
  const lastColumn = columnLetters(columns.length - 1)
  const textCell = (ref: string, value: string, style = 0) => `<c r="${ref}" t="inlineStr" s="${style}"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>`
  const metadata = ['CHUNG CƯ BLUEMOON', options.reportTitle || options.sheetName || 'Báo cáo dữ liệu',
    `Ngày xuất: ${new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(options.exportedAt ?? new Date())}`,
    `Người xuất: ${options.exportedBy || 'Chưa xác định'}`,
    `Phạm vi báo cáo: ${options.scope || describeReportScope(options.reportTitle || 'Báo cáo dữ liệu', options.filters ?? {})}`,
    `Tổng số bản ghi: ${rows.length}`]
  const colWidths = columns.map(col => Math.max(col.width ?? 0, col.header.length + 4, 12))
  const rowsXml = metadata.map((text, index) => `<row r="${index + 1}" ht="${index === 1 ? 32 : index === 4 ? 42 : 24}" customHeight="1">${textCell(`A${index + 1}`, text, index === 0 ? 5 : index === 1 ? 7 : 6)}</row>`)
  const merges = columns.length > 1 ? metadata.map((_, index) => `A${index + 1}:${lastColumn}${index + 1}`) : []

  const headerCells = columns.map((col, colIdx) => {
    const ref = `${columnLetters(colIdx)}${headerRow}`
    return `<c r="${ref}" t="inlineStr" s="1"><is><t xml:space="preserve">${escapeXml(col.header)}</t></is></c>`
  }).join('')
  rowsXml.push(`<row r="${headerRow}" ht="28" customHeight="1">${headerCells}</row>`)

  rows.forEach((row, rowIdx) => {
    const excelRow = rowIdx + headerRow + 1
    const cells = columns.map((col, colIdx) => {
      const raw = col.value(row, rowIdx)
      const ref = `${columnLetters(colIdx)}${excelRow}`
      const type = columnType(col)
      const stripe = rowIdx % 2 === 1
      const style = stripe ? 8 : 0
      if (raw === null || raw === undefined || raw === '') {
        return textCell(ref, '', style)
      }
      if (type === 'date') {
        const serial = dateSerial(String(raw))
        if (serial !== null) return `<c r="${ref}" t="n" s="${stripe ? 10 : 3}"><v>${serial}</v></c>`
      }
      if (type === 'money' && Number.isFinite(Number(raw))) {
        colWidths[colIdx] = Math.min(60, Math.max(colWidths[colIdx], Number(raw).toLocaleString('vi-VN').length + 7))
        return `<c r="${ref}" t="n" s="${stripe ? 11 : 4}"><v>${Number(raw)}</v></c>`
      }
      if (type !== 'text' && typeof raw === 'number' && Number.isFinite(raw)) {
        colWidths[colIdx] = Math.min(60, Math.max(colWidths[colIdx], String(raw).length + 3))
        return `<c r="${ref}" t="n" s="${style}"><v>${raw}</v></c>`
      }
      const text = typeof raw === 'boolean' ? (raw ? 'Có' : 'Không') : String(raw)
      colWidths[colIdx] = Math.min(60, Math.max(colWidths[colIdx], Math.min(text.length + 3, 55)))
      return textCell(ref, text, type === 'text' ? (stripe ? 9 : 2) : style)
    }).join('')
    rowsXml.push(`<row r="${excelRow}">${cells}</row>`)
  })

  const summary = options.summary ?? [{ label: 'Tổng số bản ghi', value: rows.length }]
  summary.forEach((item, index) => {
    const line = headerRow + rows.length + index + 1
    const display = typeof item.value === 'number' ? item.value.toLocaleString('vi-VN') + (item.type === 'money' ? ' VNĐ' : '') : item.value
    colWidths[colWidths.length - 1] = Math.min(60, Math.max(colWidths[colWidths.length - 1], display.length + 3))
    if (columns.length > 2) merges.push(`A${line}:${columnLetters(columns.length - 2)}${line}`)
    const valueCell = typeof item.value === 'number' && Number.isFinite(item.value)
      ? `<c r="${lastColumn}${line}" t="n" s="${item.type === 'money' ? 13 : 14}"><v>${item.value}</v></c>`
      : textCell(`${lastColumn}${line}`, String(item.value), 14)
    rowsXml.push(`<row r="${line}" ht="24" customHeight="1">${columns.length === 1 ? textCell(`A${line}`, `${item.label}: ${display}`, 12) : textCell(`A${line}`, item.label, 12) + valueCell}</row>`)
  })
  const noteRow = headerRow + rows.length + summary.length + 2
  if (columns.length > 1) merges.push(`A${noteRow}:${lastColumn}${noteRow}`)
  rowsXml.push(`<row r="${noteRow}" ht="26" customHeight="1">${textCell(`A${noteRow}`, 'Được xuất từ hệ thống quản lý chung cư BlueMoon', 15)}</row>`)

  const colsXml = columns
    .map((_, idx) => `<col min="${idx + 1}" max="${idx + 1}" width="${colWidths[idx]}" customWidth="1"/>`)
    .join('')

  return `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
<sheetViews><sheetView workbookViewId="0"><pane ySplit="${headerRow}" topLeftCell="A${headerRow + 1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
<cols>${colsXml}</cols>
<sheetData>${rowsXml.join('')}</sheetData>
<autoFilter ref="A${headerRow}:${lastColumn}${rows.length + headerRow}"/>
${merges.length ? `<mergeCells count="${merges.length}">${merges.map(ref => `<mergeCell ref="${ref}"/>`).join('')}</mergeCells>` : ''}
<printOptions horizontalCentered="1"/>
<pageMargins left="0.25" right="0.25" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>
<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>
</worksheet>`
}

function buildZipStore(entries: { path: string; data: Uint8Array }[]): Uint8Array {
  const encoder = new TextEncoder()
  const localParts: Uint8Array[] = []
  const centralParts: Uint8Array[] = []
  let offset = 0

  for (const entry of entries) {
    const nameBytes = encoder.encode(entry.path)
    const crc = crc32(entry.data)
    const size = entry.data.length

    const localHeader = new Uint8Array(30 + nameBytes.length)
    const lv = new DataView(localHeader.buffer)
    lv.setUint32(0, 0x04034b50, true)
    lv.setUint16(4, 20, true) // version needed
    lv.setUint16(6, 0x0800, true) // UTF-8 filename flag
    lv.setUint16(8, 0, true) // STORE
    lv.setUint16(10, 0, true)
    lv.setUint16(12, 0, true)
    lv.setUint32(14, crc, true)
    lv.setUint32(18, size, true)
    lv.setUint32(22, size, true)
    lv.setUint16(26, nameBytes.length, true)
    lv.setUint16(28, 0, true)
    localHeader.set(nameBytes, 30)

    const centralHeader = new Uint8Array(46 + nameBytes.length)
    const cv = new DataView(centralHeader.buffer)
    cv.setUint32(0, 0x02014b50, true)
    cv.setUint16(4, 20, true)
    cv.setUint16(6, 20, true)
    cv.setUint16(8, 0x0800, true)
    cv.setUint16(10, 0, true)
    cv.setUint16(12, 0, true)
    cv.setUint16(14, 0, true)
    cv.setUint32(16, crc, true)
    cv.setUint32(20, size, true)
    cv.setUint32(24, size, true)
    cv.setUint16(28, nameBytes.length, true)
    cv.setUint16(30, 0, true)
    cv.setUint16(32, 0, true)
    cv.setUint16(34, 0, true)
    cv.setUint16(36, 0, true)
    cv.setUint32(38, 0, true)
    cv.setUint32(42, offset, true)
    centralHeader.set(nameBytes, 46)

    localParts.push(localHeader, entry.data)
    centralParts.push(centralHeader)
    offset += localHeader.length + size
  }

  const centralSize = centralParts.reduce((sum, part) => sum + part.length, 0)
  const eocd = new Uint8Array(22)
  const ev = new DataView(eocd.buffer)
  ev.setUint32(0, 0x06054b50, true)
  ev.setUint16(4, 0, true)
  ev.setUint16(6, 0, true)
  ev.setUint16(8, entries.length, true)
  ev.setUint16(10, entries.length, true)
  ev.setUint32(12, centralSize, true)
  ev.setUint32(16, offset, true)
  ev.setUint16(20, 0, true)

  const totalLength = offset + centralSize + eocd.length
  const archive = new Uint8Array(totalLength)
  let cursor = 0
  for (const part of localParts) {
    archive.set(part, cursor)
    cursor += part.length
  }
  for (const part of centralParts) {
    archive.set(part, cursor)
    cursor += part.length
  }
  archive.set(eocd, cursor)
  return archive
}

export function buildXlsxBytes<T>(options: ExcelOptions<T>): Uint8Array {
  const encoder = new TextEncoder()
  const sheetName = sanitizeSheetName(options.sheetName || 'DanhSach')
  const columnCount = options.columns.length + (options.columns.some(column => column.header === 'STT') ? 0 : 1)
  const lastColumn = columnLetters(columnCount - 1)
  const endRow = HEADER_ROW + options.rows.length + (options.summary?.length ?? 1) + 2
  const sheetReference = escapeXml(`'${sheetName.replace(/'/g, "''")}'`)
  const contentTypes = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>`
  const rels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`
  const workbook = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<bookViews><workbookView/></bookViews>
<sheets><sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
<definedNames><definedName name="_xlnm.Print_Titles" localSheetId="0">${sheetReference}!$${HEADER_ROW}:$${HEADER_ROW}</definedName><definedName name="_xlnm.Print_Area" localSheetId="0">${sheetReference}!$A$1:$${lastColumn}$${endRow}</definedName></definedNames>
</workbook>`
  const workbookRels = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>`
  const styles = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2"><numFmt numFmtId="164" formatCode="dd/mm/yyyy"/><numFmt numFmtId="165" formatCode="#,##0 &quot;VNĐ&quot;"/></numFmts>
<fonts count="5">
<font><sz val="11"/><name val="Arial"/></font>
<font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Arial"/></font>
<font><b/><sz val="14"/><color rgb="FF0F172A"/><name val="Arial"/></font>
<font><b/><sz val="18"/><color rgb="FF0F172A"/><name val="Arial"/></font>
<font><i/><sz val="11"/><color rgb="FF64748B"/><name val="Arial"/></font>
</fonts>
<fills count="5">
<fill><patternFill patternType="none"/></fill>
<fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFFFFFFF"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFF4F7FC"/></patternFill></fill>
</fills>
<borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFDCE5F1"/></left><right style="thin"><color rgb="FFDCE5F1"/></right><top style="thin"><color rgb="FFDCE5F1"/></top><bottom style="thin"><color rgb="FFDCE5F1"/></bottom><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="16">
<xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="49" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="164" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="165" fontId="0" fillId="3" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf>
<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="49" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="164" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="165" fontId="1" fillId="2" borderId="1" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0"/>
<xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>`
  const worksheet = buildWorksheetXml(options)

  return buildZipStore([
    { path: '[Content_Types].xml', data: encoder.encode(contentTypes) },
    { path: '_rels/.rels', data: encoder.encode(rels) },
    { path: 'xl/workbook.xml', data: encoder.encode(workbook) },
    { path: 'xl/_rels/workbook.xml.rels', data: encoder.encode(workbookRels) },
    { path: 'xl/styles.xml', data: encoder.encode(styles) },
    { path: 'xl/worksheets/sheet1.xml', data: encoder.encode(worksheet) },
  ])
}

export function exportToExcel<T>(options: ExcelOptions<T> & { fileName: string; reportTitle: string; exportedBy: string; filters: NonNullable<ExcelOptions<T>['filters']> }): void {
  if (!options.exportedBy.trim()) throw new Error('Không xác định được người xuất. Vui lòng đăng nhập lại.')
  const exportedAt = options.exportedAt ?? new Date()
  const bytes = buildXlsxBytes({ ...options, exportedAt })
  const copy = new Uint8Array(bytes.byteLength)
  copy.set(bytes)
  const blob = new Blob([copy.buffer], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  })
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = excelFileName(options.fileName, exportedAt)
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export async function fetchAllPages<T>(
  loadPage: (page: number) => Promise<{ items: T[]; totalPages: number }>,
): Promise<T[]> {
  const all: T[] = []
  let page = 0
  let totalPages = 1
  while (page < totalPages) {
    const result = await loadPage(page)
    if (!Number.isInteger(result.totalPages) || result.totalPages < 0) throw new Error('Không xác định được tổng số trang dữ liệu để xuất.')
    all.push(...result.items)
    if (all.length > MAX_DATA_ROWS) throw new Error('Dữ liệu vượt giới hạn số hàng của một trang tính Excel.')
    totalPages = Math.max(1, result.totalPages)
    page += 1
  }
  return all
}

