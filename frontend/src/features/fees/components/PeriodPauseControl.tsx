import { useState } from 'react'
import { IconButton } from '../../../components/ui/ActionButton'
import { ConfirmDialog } from '../../../components/ui/Modal'
import { api } from '../../../lib/api'
import type { FeePeriod } from '../types'

export function PeriodPauseControl({ period, onChanged }: { period: FeePeriod; onChanged: () => void }) {
  const [open, setOpen] = useState(false)
  const paused = period.displayState === 'PAUSED'
  if (!['COLLECTING', 'PAUSED'].includes(period.displayState)) return null
  const label = paused ? 'Tiếp tục thu phí' : 'Tạm dừng thu phí'
  return <>
    <IconButton action={paused ? 'activate' : 'deactivate'} label={label} tooltipLabel={label} onClick={() => setOpen(true)} />
    <ConfirmDialog open={open} title={label} confirmLabel={label} onClose={() => setOpen(false)}
      description={paused ? 'Cho phép nhận thanh toán trở lại. Hóa đơn, đơn giá và hạn thanh toán được giữ nguyên; không phát hành lại hóa đơn.' : 'Tạm ngừng nhận thanh toán cho các hóa đơn của đợt này. Bạn có thể tiếp tục lại; hóa đơn đã thanh toán và công nợ được giữ nguyên.'}
      onConfirm={async () => {
        const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
        await api(`/fee-periods/${period.id}/${paused ? 'resume' : 'pause'}`, {
          method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: '{}',
        })
        onChanged()
      }} />
  </>
}
