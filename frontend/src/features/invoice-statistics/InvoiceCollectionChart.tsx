import type { InvoiceTotals } from './types'

/** BigInt preserves money; conversion to Number is limited to a bounded visual percentage. */
function width(amount: string, total: string) { const base = BigInt(total); return base === 0n ? 0 : Number((BigInt(amount) * 10000n + base / 2n) / base) / 100 }
export function InvoiceCollectionChart({ totals }: { totals: InvoiceTotals }) {
  const rows = [
    { label: 'Phải thu', amount: totals.totalAmount, tone: 'total' },
    { label: 'Đã thu', amount: totals.paidAmount, tone: 'paid' },
    { label: 'Chưa thu', amount: totals.unpaidAmount, tone: 'unpaid' },
  ]
  return <section className="panel invoice-collection-chart" aria-label="So sánh phải thu, đã thu và chưa thu">
    <div className="invoice-collection-heading"><h2>Tiến độ thu tiền</h2><p>Tỷ lệ thu tiền <strong>{totals.collectionRate.replace('.', ',')}%</strong></p></div>
    {BigInt(totals.totalAmount) === 0n ? <p className="ui-hint">Chưa có số tiền phải thu. Tỷ lệ thu tiền là 0%.</p> : rows.map(row => {
      const percent = width(row.amount, totals.totalAmount)
      return <div className="invoice-collection-row" key={row.tone}><span>{row.label}</span><div className="invoice-collection-track" aria-hidden="true"><div className={`invoice-collection-bar is-${row.tone}`} style={{ width: `${percent}%` }} /></div><span>{percent.toLocaleString('vi-VN', { maximumFractionDigits: 2 })}%</span></div>
    })}
  </section>
}
