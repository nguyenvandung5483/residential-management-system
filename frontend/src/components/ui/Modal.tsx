import { Children, Fragment, isValidElement, useEffect, useId, useRef, useState } from 'react'
import type { ComponentProps, ReactElement, ReactNode, RefObject } from 'react'
import { Button } from './Button'
import { IconButton } from './ActionButton'
import { lockScroll } from './scrollLock'

function contentNodes(children: ReactNode): ReactNode[] {
  return Children.toArray(children).flatMap(child => isValidElement<{ children?: ReactNode }>(child) && child.type === Fragment
    ? contentNodes(child.props.children) : [child])
}

function ModalSections({ children }: { children: ReactNode }) {
  const nodes = contentNodes(children)
  const isFooter = (node: ReactNode) => isValidElement<{ className?: string }>(node)
    && /(?:^|\s)(?:ui-modal-actions|profile-actions)(?:\s|$)/.test(node.props.className || '')
  return <>
    <div className="ui-modal-body">{nodes.filter(node => !isFooter(node))}</div>
    {nodes.some(isFooter) && <div className="ui-modal-footer">{nodes.filter(isFooter)}</div>}
  </>
}

export function ModalForm({ children, className = '', ...props }: ComponentProps<'form'>) {
  return <form {...props} className={`ui-modal-form ${className}`}><ModalSections>{children}</ModalSections></form>
}

function ModalContent({ children }: { children: ReactNode }) {
  const nodes = contentNodes(children)
  const form = nodes.find(node => isValidElement(node) && node.type === 'form') as ReactElement<ComponentProps<'form'>> | undefined
  if (form) {
    const index = nodes.indexOf(form)
    return <ModalForm {...form.props}>{nodes.slice(0, index)}{form.props.children}{nodes.slice(index + 1)}</ModalForm>
  }
  // Components that own their form use ModalForm, keeping submit controls inside the form.
  if (nodes.length === 1 && isValidElement(nodes[0]) && typeof nodes[0].type !== 'string') return nodes[0]
  return <ModalSections>{children}</ModalSections>
}

type Props = { open: boolean; title: string; children: ReactNode; onClose: () => void; busy?: boolean; initialFocus?: RefObject<HTMLElement | null> }

export function Modal({ open, title, children, onClose, busy = false, initialFocus }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  useEffect(() => {
    const node = dialog.current
    if (!node || !open) return
    const previous = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const unlock = lockScroll(document.getElementById('main-content') || document.documentElement)
    const parentScroll = node.parentElement?.closest<HTMLElement>('.ui-modal-body')
    const unlockParent = parentScroll ? lockScroll(parentScroll) : undefined
    if (!node.open) node.showModal()
    initialFocus?.current?.focus()
    return () => { node.close(); unlockParent?.(); unlock(); previous?.focus({ preventScroll: true }) }
  }, [open, initialFocus])
  return <dialog ref={dialog} className="ui-modal" aria-labelledby={titleId} aria-busy={busy || undefined} closedby={busy ? 'none' : 'closerequest'}
    onKeyDown={event => { if (busy && event.key === 'Escape') { event.preventDefault(); event.stopPropagation() } }}
    onCancel={event => { event.preventDefault(); if (!busy) onClose() }}>
    <div className="ui-modal-heading"><h2 id={titleId}>{title}</h2><IconButton action="close" label="Đóng hộp thoại" disabled={busy} onClick={onClose} /></div>
    <div className="ui-modal-content"><ModalContent>{children}</ModalContent></div>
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

export function WarningDialog({ description, onClose }: { description: string; onClose: () => void }) {
  const closeButton = useRef<HTMLButtonElement>(null)
  return <Modal open title="Không thể thực hiện thao tác" onClose={onClose} initialFocus={closeButton}>
    <p role="alert" className="description">{description}</p>
    <div className="ui-modal-actions"><Button ref={closeButton} onClick={onClose}>Đã hiểu</Button></div>
  </Modal>
}
