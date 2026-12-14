import assert from 'node:assert/strict'
import { createElement as h } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'
import { readdir, readFile } from 'node:fs/promises'
import ts from 'typescript'

async function auditExportPositions(directory) {
  let buttons = 0
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const path = new URL(entry.name + (entry.isDirectory() ? '/' : ''), directory)
    if (entry.isDirectory()) { buttons += await auditExportPositions(path); continue }
    if (!entry.name.endsWith('.tsx')) continue
    const source = ts.createSourceFile(path.pathname, await readFile(path, 'utf8'), ts.ScriptTarget.Latest, true, ts.ScriptKind.TSX)
    function visit(node) {
      if (ts.isCallExpression(node) && node.expression.getText(source) === 'exportToExcel') {
        const options = node.arguments[0]
        assert.ok(ts.isObjectLiteralExpression(options))
        const names = options.properties.map(property => property.name?.getText(source))
        for (const required of ['exportedBy', 'reportTitle', 'filters', 'columns']) {
          assert.ok(names.includes(required), `${required} missing from ${path.pathname}`)
        }
        assert.ok(!options.getText(source).includes('maskIdentityNumber'), `Export must use complete authorized identities: ${path.pathname}`)
      }
      if (ts.isJsxSelfClosingElement(node) && node.tagName.getText(source) === 'ExportExcelButton') {
        buttons++
        let allowed = false
        for (let parent = node.parent; parent; parent = parent.parent) {
          if (ts.isJsxAttribute(parent) && parent.name.getText(source) === 'exportAction') allowed = true
          if (ts.isJsxElement(parent)) {
            const classes = parent.openingElement.attributes.properties.find(attribute =>
              ts.isJsxAttribute(attribute) && attribute.name.getText(source) === 'className')
            if (classes?.initializer && ts.isStringLiteral(classes.initializer) && classes.initializer.text.split(/\s+/).includes('ui-filter-actions')) allowed = true
          }
          if (ts.isJsxElement(parent) && parent.openingElement.tagName.getText(source) === 'ExportTableToolbar') allowed = true
        }
        assert.ok(allowed, `Export action must use the table export slot, filter action row or dedicated toolbar: ${path.pathname}`)
      }
      ts.forEachChild(node, visit)
    }
    visit(source)
  }
  return buttons
}

const server = await createServer({ server: { middlewareMode: true }, appType: 'custom' })
try {
  const { DataTableCard } = await server.ssrLoadModule('/src/components/ui/ListPageLayout.tsx')
  const { ExportExcelButton } = await server.ssrLoadModule('/src/components/ui/ExportExcelButton.tsx')
  const html = renderToStaticMarkup(h(DataTableCard, {
    title: 'Danh sách', count: 123, countLabel: 'nhân khẩu',
    toolbar: h('div', null, 'Bộ lọc nâng cao'),
    exportAction: h(ExportExcelButton, { onExport: () => {} }),
  }, h('table', null, h('tbody', null, h('tr', null, h('td', null, 'Dữ liệu'))))))
  assert.ok(html.indexOf('ui-data-card-heading-actions') < html.indexOf('Bộ lọc nâng cao'))
  assert.ok(html.indexOf('Bộ lọc nâng cao') < html.indexOf('<table'))
  assert.ok(html.indexOf('ui-data-card-heading-actions') < html.indexOf('<table'))
  assert.ok(html.indexOf('123') < html.indexOf('excel-export-button'))
  assert.equal(html.split('123').length - 1, 1)
  assert.ok(html.includes('lucide-file-spreadsheet'))
  assert.ok(html.includes('Xuất danh sách'))
  const readOnly = renderToStaticMarkup(h(DataTableCard, { title: 'Danh sách', count: 5, exportAction: false }, h('table')))
  assert.ok(!readOnly.includes('excel-export-toolbar'))
  assert.ok(!readOnly.includes('Xuất danh sách'))
  const buttons = await auditExportPositions(new URL('../src/features/', import.meta.url))
  assert.ok(buttons >= 15)
  console.log(`Audited ${buttons} export actions: all use table export slots, filter actions or dedicated toolbars.`)
  console.log('Table heading: count and export action appear once; filters precede table data.')
} finally {
  await server.close()
}
