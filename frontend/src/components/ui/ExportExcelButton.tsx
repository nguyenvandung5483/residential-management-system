import { useState } from 'react'
import { AppIcon } from './AppIcon'
import { Button } from './Button'

export function ExportExcelButton({
  onExport,
  disabled = false,
  label = 'Xuất Excel',
}: {
  onExport: () => Promise<void> | void
  disabled?: boolean
  label?: string
}) {
  const [busy, setBusy] = useState(false)

  async function handleClick() {
    if (busy || disabled) return
    setBusy(true)
    try {
      await onExport()
    } finally {
      setBusy(false)
    }
  }

  return (
    <Button
      type="button"
      variant="secondary"
      disabled={disabled}
      busy={busy}
      busyLabel="Đang xuất…"
      onClick={() => void handleClick()}
    >
      <AppIcon name="download" />
      {label}
    </Button>
  )
}
