import { useRef, useState } from 'react'
import { AppIcon } from './AppIcon'
import { Button } from './Button'
import './excel-export.css'

export function ExportExcelButton({
  onExport,
  disabled = false,
  label = 'Xuất danh sách',
}: {
  onExport: () => Promise<void> | void
  disabled?: boolean
  label?: string
}) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const pending = useRef(false)

  async function handleClick() {
    if (pending.current || disabled) return
    pending.current = true
    setError('')
    setBusy(true)
    try {
      await onExport()
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không xuất được Excel. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <span className="excel-export-control"><Button
      type="button"
      variant="secondary"
      className="excel-export-button"
      disabled={disabled || busy}
      aria-busy={busy}
      aria-label={busy ? 'Đang xuất…' : label}
      onClick={() => void handleClick()}
    >
      <AppIcon name="excel" strokeWidth={2} />
      {busy ? 'Đang xuất…' : label}
    </Button>{error && <span className="excel-export-error" role="alert">{error}</span>}</span>
  )
}
