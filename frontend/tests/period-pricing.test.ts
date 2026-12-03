import test from 'node:test'
import assert from 'node:assert/strict'
import { normalizeUnitPrice, formatUnitPrice, parseVietnamesePrice, formatRate } from '../src/features/fees/pricing.ts'

test('Vietnamese grouped rate input preserves exact decimals', () => {
  assert.equal(parseVietnamesePrice('5.000'), '5000.00')
  assert.equal(parseVietnamesePrice('7.000,25'), '7000.25')
  assert.equal(parseVietnamesePrice('5.00'), null)
  assert.equal(parseVietnamesePrice('0'), null)
  assert.equal(formatRate('5000.00'), '5.000')
})
test('preserves maximum DECIMAL(15,2) precision and comma/dot decimal input', () => {
  assert.equal(normalizeUnitPrice('9999999999999,99'), '9999999999999.99')
  assert.equal(normalizeUnitPrice(' 000001.2 '), '1.20')
  assert.equal(normalizeUnitPrice('0,01'), '0.01')
})
test('rejects ambiguous, rounded, zero, negative and overflowing amounts', () => {
  for (const value of ['', '0', '0,00', '-1', '1.234', '1.234,56', '1,234.56', '1e3', '10000000000000', 'NaN', 'Infinity']) assert.equal(normalizeUnitPrice(value), null, value)
})
test('formats exact decimal strings without using a floating point number', () => {
  assert.equal(formatUnitPrice('9999999999999.99'), '9.999.999.999.999,99')
  assert.equal(formatUnitPrice('0.01'), '0,01')
  assert.equal(formatUnitPrice('invalid'), '—')
})
