import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import test from 'node:test'
import ts from 'typescript'

async function loadModule(path) {
  const source = await readFile(new URL(path, import.meta.url), 'utf8')
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 },
  })
  return import(`data:text/javascript;base64,${Buffer.from(outputText).toString('base64')}`)
}
const { moneyChartScale } = await loadModule('../src/features/invoice-statistics/chartScale.ts')
const { summarizePeriods } = await loadModule('../src/features/invoice-statistics/overview.ts')

test('chart scales cover small and large amounts with space for value labels', () => {
  for (const peak of [1, 100, 100_000, 820_400, 1_000_000, 1_000_000_000]) {
    const scale = moneyChartScale([0, peak])
    assert.ok(scale.ceiling > peak)
    assert.equal(scale.ticks[0], scale.ceiling)
    assert.equal(scale.ticks.at(-1), 0)
    assert.ok(scale.ticks.length >= 5 && scale.ticks.length <= 6)
  }
  assert.equal(moneyChartScale([100_000]).unit, 'nghìn đồng')
  assert.equal(moneyChartScale([10_000_000]).unit, 'triệu đồng')
  assert.equal(moneyChartScale([10_000_000_000]).unit, 'tỷ đồng')
})

test('empty charts retain a finite scale', () => {
  for (const values of [[], [0, 0]]) {
    const scale = moneyChartScale(values)
    assert.ok(Number.isFinite(scale.ceiling) && scale.ceiling > 0)
    assert.equal(scale.unit, 'đồng')
  }
})

test('overdue amounts and invoices are excluded from the unpaid display group', () => {
  const totals = summarizePeriods([{ totals: {
    totalAmount: '820400.00', paidAmount: '100000.00', unpaidAmount: '720400.00', overdueAmount: '200000.00',
    invoiceCount: 5, paidCount: 1, unpaidCount: 4, overdueCount: 1,
  } }])
  assert.equal(totals.unpaidAmount, '520400')
  assert.equal(totals.unpaidCount, 3)
  assert.equal(BigInt(totals.paidAmount) + BigInt(totals.unpaidAmount) + BigInt(totals.overdueAmount), BigInt(totals.totalAmount))
  assert.equal(totals.paidCount + totals.unpaidCount + totals.overdueCount, totals.invoiceCount)
  assert.equal(summarizePeriods([]).collectionRate, '0.00')
})
