import { useState } from 'react'
import { AppIcon } from '../../components/ui/AppIcon'
import { formatMoney } from '../../lib/format'
import type { InvoiceStatistics } from './types'

export function FeeCharts({ data }: { data: InvoiceStatistics }) {
  const [year, setYear] = useState(Number(data.asOfDate.slice(0, 4)))
  const years = [...new Set([year, ...data.periods.map(p => p.year)])].sort((a,b) => b-a)
  const values = Array.from({length:12}, (_, i) => data.periods.filter(p => p.year === year && p.month === i+1).reduce((sum,p) => sum + BigInt(p.totals.paidAmount), 0n))
  const max = values.reduce((a,b) => a>b?a:b, 0n) || 800000n
  const total = BigInt(data.totals.totalAmount)
  const pct = (v: bigint) => total ? Number(v * 10000n / total)/100 : 0
  const paid = pct(BigInt(data.totals.paidAmount)), overdue = pct(BigInt(data.totals.overdueAmount))
  return <div className="fee-charts"><section className="panel fee-donut-panel"><h2><AppIcon name="collectionShare" />Tình hình thu phí</h2><div className="fee-donut-content"><div className="fee-donut" role="img" aria-label={`Đã thanh toán ${data.totals.collectionRate}%`} style={{background: total ? `conic-gradient(#36b86a 0 ${paid}%, #ffcc16 ${paid}% ${100-overdue}%, #ff594f ${100-overdue}% 100%)` : '#e4eaf4'}}><div><strong>{data.totals.collectionRate.replace('.', ',')}%</strong><span>Đã thanh toán</span></div></div><ul className="fee-legend"><li><i className="paid" />Đã thanh toán</li><li><i className="unpaid" />Chưa thanh toán</li><li><i className="overdue" />Quá hạn</li></ul></div></section><section className="panel fee-month-panel"><div className="fee-chart-heading"><h2><AppIcon name="statistics" />Số tiền đã thanh toán theo tháng</h2><select aria-label="Năm thống kê" value={year} onChange={e=>setYear(Number(e.target.value))}>{years.map(y=><option key={y} value={y}>Năm {y}</option>)}</select></div><div className="fee-month-chart"><div className="fee-y-axis">{[4,3,2,1,0].map(n=><span key={n}>{formatMoney(String(max*BigInt(n)/4n))}</span>)}</div><div className="fee-bars">{values.map((v,i)=><div className="fee-bar-column" key={i}><div className="fee-bar-space"><div title={formatMoney(String(v))} style={{height:`${Number(v*10000n/max)/100}%`}} /></div><span>Tháng {i+1}</span></div>)}</div></div><p className="fee-chart-note">Theo tháng của đợt thu.</p></section></div>
}
