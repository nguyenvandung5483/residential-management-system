import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Modal } from '../../components/ui/Modal'
import { Table } from '../../components/ui/Table'
import { formatMoney } from '../../lib/format'
import type { UtilityTierBreakdown, UtilityType } from './types'
import './utility.css'

type Props = {
  open: boolean
  utilityType: UtilityType
  title?: string
  breakdown: UtilityTierBreakdown | null
  onClose: () => void
}

function fmtNum(v: number | string | null | undefined) {
  if (v === null || v === undefined || v === '') return '—'
  const num = Number(v)
  return Number.isFinite(num) ? num.toLocaleString('vi-VN', { maximumFractionDigits: 2 }) : String(v)
}

export function UtilityTierBreakdownModal({ open, utilityType, title, breakdown, onClose }: Props) {
  const unit = utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'
  const defaultTitle = utilityType === 'ELECTRICITY' ? 'Chi tiết tính tiền điện bậc thang' : 'Chi tiết tính tiền nước bậc thang'

  return (
    <Modal open={open} title={title || defaultTitle} onClose={onClose}>
      {!breakdown ? (
        <p className="description">Chưa có dữ liệu chi tiết bậc thang cho khoản phí này.</p>
      ) : (
        <div className="utility-breakdown">
          <div className="utility-breakdown-summary">
            <div>
              <span>Chỉ số cũ</span>
              <strong>{fmtNum(breakdown.previousReading)} {unit}</strong>
            </div>
            <div>
              <span>Chỉ số mới</span>
              <strong>{fmtNum(breakdown.currentReading)} {unit}</strong>
            </div>
            <div>
              <span>Sản lượng tiêu thụ</span>
              <strong>
                {fmtNum(breakdown.consumption)} {unit}
                {breakdown.isMeterReset && (
                  <>
                    {' '}
                    <Badge tone="warning">Thay công tơ</Badge>
                  </>
                )}
              </strong>
            </div>
          </div>

          <Table
            caption="Bảng tính chi tiết theo bậc thang"
            rows={breakdown.tiers}
            rowKey={row => String(row.tierOrder)}
            columns={[
              { key: 'tier', title: 'Bậc', render: r => `Bậc ${r.tierOrder}` },
              {
                key: 'range',
                title: `Định mức (${unit})`,
                render: r => (r.to === null ? `Từ > ${fmtNum(r.from)}` : `${fmtNum(r.from)} – ${fmtNum(r.to)}`),
              },
              { key: 'qty', title: `Sản lượng (${unit})`, align: 'right', render: r => fmtNum(r.quantity) },
              { key: 'price', title: 'Đơn giá', align: 'right', render: r => formatMoney(r.unitPrice) },
              { key: 'amount', title: 'Thành tiền', align: 'right', render: r => formatMoney(r.amount) },
            ]}
          />

          <dl className="utility-breakdown-totals">
            <div>
              <dt>Tiền trước thuế ({utilityType === 'ELECTRICITY' ? 'tiền điện' : 'tiền nước'})</dt>
              <dd>{formatMoney(breakdown.subtotal)}</dd>
            </div>
            {Number(breakdown.envFeeRate) > 0 && (
              <div>
                <dt>Phí bảo vệ môi trường ({fmtNum(breakdown.envFeeRate)}%)</dt>
                <dd>{formatMoney(breakdown.envFeeAmount)}</dd>
              </div>
            )}
            <div>
              <dt>Thuế GTGT / VAT ({fmtNum(breakdown.vatRate)}%)</dt>
              <dd>{formatMoney(breakdown.vatAmount)}</dd>
            </div>
            <div className="utility-breakdown-grand">
              <dt>Tổng cộng phải thanh toán</dt>
              <dd>{formatMoney(breakdown.totalAmount)}</dd>
            </div>
          </dl>
        </div>
      )}
      <div className="ui-modal-actions">
        <Button variant="secondary" onClick={onClose}>
          <AppIcon name="close" />
          Đóng
        </Button>
      </div>
    </Modal>
  )
}
