import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { createPortal } from 'react-dom'

export function Tooltip({ label, children, disabled = false, onlyWhenLabelHidden = false }: { label: string; children: ReactNode; disabled?: boolean; onlyWhenLabelHidden?: boolean }) {
  const id = useId()
  const anchor = useRef<HTMLSpanElement>(null)
  const popup = useRef<HTMLSpanElement>(null)
  const [open, setOpen] = useState(false)
  const [parent, setParent] = useState<HTMLElement | null>(null)
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)
  const [visible, setVisible] = useState(false)
  useEffect(() => () => clearTimeout(timer.current), [])
  function show() {
    clearTimeout(timer.current)
    if (onlyWhenLabelHidden) {
      const visibleLabel = anchor.current?.querySelector<HTMLElement>('.ui-action-label')
      if (visibleLabel && visibleLabel.getClientRects().length > 0) return
    }
    timer.current = setTimeout(() => { setParent(anchor.current?.closest('dialog') || document.body); setOpen(true); setVisible(true) }, 250)
  }
  function hide() {
    clearTimeout(timer.current)
    setVisible(false)
    timer.current = setTimeout(() => setOpen(false), 120)
  }
  useLayoutEffect(() => {
    if (!open || !popup.current || !anchor.current) return
    const node = popup.current
    const trigger = anchor.current
    const button = trigger.querySelector('button, a')
    const previousDescription = button?.getAttribute('aria-describedby')
    button?.setAttribute('aria-describedby', [previousDescription, id].filter(Boolean).join(' '))
    if (node.showPopover) node.showPopover()
    const position = () => {
      const rect = trigger.getBoundingClientRect()
      const box = node.getBoundingClientRect()
      node.style.left = `${Math.max(8, Math.min(innerWidth - box.width - 8, rect.left + (rect.width - box.width) / 2))}px`
      node.style.top = `${rect.top >= box.height + 12 ? rect.top - box.height - 8 : Math.min(innerHeight - box.height - 8, rect.bottom + 8)}px`
    }
    position()
    window.addEventListener('resize', position)
    window.addEventListener('scroll', position, true)
    return () => {
      if (previousDescription) button?.setAttribute('aria-describedby', previousDescription)
      else button?.removeAttribute('aria-describedby')
      window.removeEventListener('resize', position); window.removeEventListener('scroll', position, true)
    }
  }, [open, id])
  return <span ref={anchor} className="ui-tooltip-anchor" role={disabled ? 'group' : undefined} tabIndex={disabled ? 0 : undefined}
    aria-label={disabled ? label : undefined} aria-disabled={disabled || undefined}
    onPointerEnter={show} onPointerLeave={() => { if (!anchor.current?.contains(document.activeElement)) hide() }}
    onFocus={show} onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) hide() }}
    onKeyDown={event => { if (event.key === 'Escape') hide() }}>
    {children}
    {open && parent && createPortal(<span ref={popup} id={id} role="tooltip" popover="manual" className={`ui-tooltip ${visible ? 'is-visible' : ''}`}>{label}</span>, parent)}
  </span>
}
