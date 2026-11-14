import test from 'node:test'
import assert from 'node:assert/strict'
import { formatMoney, formatArea, formatDate, formatDateTime } from '../src/lib/format.ts'

test('VND integers preserve all digits, including values beyond Number precision', () => {
  assert.equal(formatMoney('840000').replace(/\s/g, ' '), '840.000 ₫')
  assert.equal(formatMoney('999999999999999999').replace(/\s/g, ' '), '999.999.999.999.999.999 ₫')
  assert.equal(formatMoney('0').replace(/\s/g, ' '), '0 ₫')
  assert.equal(formatMoney('840000.00'), formatMoney('840000'))
})
test('money does not silently round fractional VND or unsafe numeric values', () => {
  for (const value of [null, undefined, '', ' ', 'NaN', Infinity, NaN, 9007199254740992, '840000.5', '1,000']) assert.equal(formatMoney(value), '—')
})
test('area uses Vietnamese separators, a unit and explicit missing data', () => {
  assert.equal(formatArea('70.50'), '70,5 m²')
  assert.equal(formatArea(0), '0 m²')
  assert.equal(formatArea('82.25'), '82,25 m²')
  for (const value of [null, undefined, '', 'wrong', Infinity]) assert.equal(formatArea(value), '—')
})
test('business dates remain calendar dates and validate leap years', () => {
  assert.equal(formatDate('2026-11-14'), '14/11/2026')
  assert.equal(formatDate('2024-02-29'), '29/02/2024')
  for (const value of ['2026-02-29', '2026-02-30', '2026-13-01', '2026-11-14T00:00:00Z', '', null]) assert.equal(formatDate(value), '—')
})
test('timestamps cross midnight correctly in Vietnam regardless of host timezone', () => {
  const result = formatDateTime('2026-11-13T18:30:00Z')
  assert.match(result, /14\/11\/2026/)
  assert.match(result, /01:30/)
  assert.equal(formatDateTime('2026-11-14T01:30:00+07:00'), result)
})
test('timestamps reject missing timezone and invalid calendar/time values', () => {
  for (const value of ['2026-11-14T03:30:00', '2026-02-30T03:30:00Z', '2026-11-14T24:00:00Z', 'wrong', null]) assert.equal(formatDateTime(value), '—')
})
