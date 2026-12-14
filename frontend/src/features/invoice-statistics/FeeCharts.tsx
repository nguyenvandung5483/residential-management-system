import { SelectControl } from '../../components/ui/SelectControl'
import { AppIcon } from '../../components/ui/AppIcon'
import { formatMoney } from '../../lib/format'
import { moneyChartScale } from './chartScale'
import type { InvoiceStatistics } from './types'

export function FeeCharts({ data, year, years, onYearChange }: {
  data: InvoiceStatistics; year: number; years: number[]; onYearChange: (year: string) => void
}) {
  const values = Array.from({ length: 12 }, (_, index) => data.periods
    .filter(period => period.year === year && period.month === index + 1)
    .reduce((sum, period) => sum + Number(period.totals.paidAmount), 0))
  const scale = moneyChartScale(values)
  const total = Number(data.totals.totalAmount)
  const pct = (value: string) => total ? Number(value) / total * 100 : 0
  const paid = pct(data.totals.paidAmount), overdue = pct(data.totals.overdueAmount)
  const unpaid = pct(data.totals.unpaidAmount)
  const percent = (value: number) => `${value.toLocaleString('vi-VN', { maximumFractionDigits: 2 })}%`
  return <div className="fee-charts">
    <section className="panel fee-donut-panel">
      <h2><AppIcon name="collectionShare" />Tình hình thu phí</h2>
      <div className="fee-donut-content">
        <div className="fee-donut" role="img" aria-label={`Đã thanh toán ${percent(paid)}, chưa thanh toán ${percent(unpaid)}, quá hạn ${percent(overdue)}`}
          style={{ background: total ? `conic-gradient(#36b86a 0 ${paid}%, #ffcc16 ${paid}% ${paid + unpaid}%, #ff594f ${paid + unpaid}% 100%)` : '#e4eaf4' }}>
          <div><strong>{percent(paid)}</strong><span>Đã thanh toán</span></div>
        </div>
        <ul className="fee-legend">
          <li><i className="paid" /><span>Đã thanh toán</span><strong>{percent(paid)}</strong></li>
          <li><i className="unpaid" /><span>Chưa thanh toán</span><strong>{percent(unpaid)}</strong></li>
          <li><i className="overdue" /><span>Quá hạn</span><strong>{percent(overdue)}</strong></li>
        </ul>
      </div>
    </section>
    <section className="panel fee-month-panel">
      <div className="fee-chart-heading">
        <h2><AppIcon name="statistics" />Tiền đã thanh toán theo tháng của đợt thu</h2>
        <div className="fee-chart-year">
          <SelectControl aria-label="Năm của biểu đồ thu phí" value={year} onChange={event => onYearChange(event.target.value)}>
            {years.map(value => <option key={value} value={value}>{value}</option>)}
          </SelectControl>
        </div>
      </div>
        <div className="fee-month-chart-scroll"><div className="fee-month-chart">
          <div className="fee-y-axis">{scale.ticks.map(value => <span key={value}>{scale.format(value)}</span>)}</div>
          <div className="fee-bars" style={{ backgroundSize: `100% ${100 / (scale.ticks.length - 1)}%` }}>
            {values.map((value, index) => <div className="fee-bar-column" key={index}>
              <div className="fee-bar-space"><div role="img" aria-label={`Tháng ${index + 1}: ${formatMoney(String(value))}`} title={formatMoney(String(value))} style={{ height: `${value / scale.ceiling * 100}%` }} /></div>
              {value === 0 && <small className="fee-bar-zero">0</small>}
              <span>Tháng {index + 1}</span>
            </div>)}
          </div>
        </div></div>
        <p className="fee-chart-note">Đơn vị: {scale.unit} · Theo tháng của đợt thu</p>
    </section>
  </div>
}
