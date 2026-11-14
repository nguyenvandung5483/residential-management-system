import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode, RefObject } from 'react'
import { Button } from './Button'

type Props = { open: boolean; title: string; children: ReactNode; onClose: () => void; busy?: boolean; initialFocus?: RefObject<HTMLElement | null> }

export function Modal({ open, title, children, onClose, busy = false, initialFocus }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  useEffect(() => {
    const node = dialog.current
    if (!node || !open) return
    const previous = document.activeElement instanceof HTMLElement ? document.activeElement : null
    if (!node.open) node.showModal()
    initialFocus?.current?.focus()
    return () => { node.close(); previous?.focus() }
  }, [open, initialFocus])
  return <dialog ref={dialog} className="ui-modal" aria-labelledby={titleId} aria-busy={busy || undefined}
    onCancel={event => { event.preventDefault(); if (!busy) onClose() }}>
    <div className="ui-modal-heading"><h2 id={titleId}>{title}</h2><Button variant="secondary" disabled={busy} onClick={onClose} aria-label="Đóng hộp thoại">×</Button></div>
    {children}
  </dialog>
}

type ConfirmProps = { open: boolean; title: string; description: string; confirmLabel?: string; onClose: () => void; onConfirm: () => void | Promise<void>; danger?: boolean; children?: ReactNode }

export function ConfirmDialog({ open, title, description, confirmLabel = 'Xác nhận', onClose, onConfirm, danger, children }: ConfirmProps) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const pending = useRef(false)
  const cancelButton = useRef<HTMLButtonElement>(null)
  useEffect(() => { if (open) setError('') }, [open])
  async function confirm() {
    if (pending.current) return
    pending.current = true
    setBusy(true)
    setError('')
    try { await onConfirm(); onClose() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thực hiện được. Vui lòng thử lại.') }
    finally { pending.current = false; setBusy(false) }
  }
  return <Modal open={open} title={title} onClose={onClose} busy={busy} initialFocus={cancelButton}>
    <p className="description">{description}</p>
    {children && <fieldset disabled={busy} style={{ border: 0, padding: 0, margin: 0 }}>{children}</fieldset>}
    {error && <p className="login-error" role="alert">{error}</p>}
    <div className="ui-modal-actions"><Button ref={cancelButton} variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
      <Button variant={danger ? 'danger' : 'primary'} busy={busy} onClick={() => void confirm()}>{confirmLabel}</Button></div>
  </Modal>
}
