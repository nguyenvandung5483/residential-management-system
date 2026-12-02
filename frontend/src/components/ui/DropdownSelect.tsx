import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react'
import type { AriaAttributes, CSSProperties, KeyboardEvent, Ref } from 'react'
import { createPortal } from 'react-dom'
import './dropdown-select.css'

export type DropdownOption = { value: string; label: string; disabled?: boolean }
type Props = { id?: string; label?: string; value: string; options: readonly DropdownOption[]; onValueChange: (value: string) => void; disabled?: boolean;
  className?: string; triggerRef?: Ref<HTMLButtonElement>; required?: boolean; name?: string;
  'aria-invalid'?: AriaAttributes['aria-invalid']; 'aria-describedby'?: string; 'aria-label'?: string }

export function DropdownSelect({ id, label, value, options, onValueChange, disabled, className = '', triggerRef, required, name,
  'aria-invalid': invalid, 'aria-describedby': describedBy, 'aria-label': ariaLabel }: Props) {
  const generatedId = useId()
  const triggerId = id || generatedId
  const listId = `${triggerId}-options`
  const trigger = useRef<HTMLButtonElement>(null)
  const menu = useRef<HTMLDivElement>(null)
  const search = useRef({ text: '', time: 0 })
  const [open, setOpen] = useState(false)
  const selected = options.findIndex(option => option.value === value)
  const [active, setActive] = useState(0)
  const [position, setPosition] = useState<CSSProperties>({ visibility: 'hidden' })
  const enabled = options.map((option, index) => option.disabled ? -1 : index).filter(index => index >= 0)
  const expanded = open && !disabled && enabled.length > 0

  function show(index = selected < 0 ? 0 : selected) {
    if (disabled || !enabled.length || trigger.current?.matches(':disabled')) return
    search.current = { text: '', time: 0 }
    setActive(options[index]?.disabled ? enabled[0] : index)
    setOpen(true)
  }
  function choose(index: number) {
    const option = options[index]
    if (!option || option.disabled) return
    setOpen(false)
    onValueChange(option.value)
    trigger.current?.focus({ preventScroll: true })
  }
  useLayoutEffect(() => {
    if (!expanded) return
    const popup = menu.current
    if (popup && !popup.matches(':popover-open')) popup.showPopover()
    function place() {
      const rect = trigger.current?.getBoundingClientRect()
      if (!rect) return
      const below = window.innerHeight - rect.bottom - 12
      const above = rect.top - 12
      const width = Math.min(Math.max(rect.width, 200), window.innerWidth - 16)
      if (popup) popup.style.width = `${width}px`
      const desiredHeight = Math.min(280, (popup?.scrollHeight || 180) + 2)
      const upward = below < desiredHeight && above > below
      setPosition({ position: 'fixed', width, left: Math.max(8, Math.min(rect.left, window.innerWidth - width - 8)),
        maxHeight: Math.max(40, Math.min(280, upward ? above : below)),
        ...(upward ? { bottom: window.innerHeight - rect.top + 6 } : { top: rect.bottom + 6 }) })
    }
    place()
    window.addEventListener('resize', place)
    window.addEventListener('scroll', place, true)
    return () => { window.removeEventListener('resize', place); window.removeEventListener('scroll', place, true); if (popup?.matches(':popover-open')) popup.hidePopover() }
  }, [expanded])
  useEffect(() => {
    if (!expanded) return
    function outside(event: PointerEvent) {
      const target = event.target as Node
      if (!trigger.current?.contains(target) && !menu.current?.contains(target)) setOpen(false)
    }
    document.addEventListener('pointerdown', outside, true)
    return () => document.removeEventListener('pointerdown', outside, true)
  }, [expanded])
  useEffect(() => {
    if (expanded) document.getElementById(`${listId}-${active}`)?.scrollIntoView({ block: 'nearest' })
  }, [expanded, active, listId])

  function keyDown(event: KeyboardEvent<HTMLButtonElement>) {
    if (event.key === 'Tab') { setOpen(false); return }
    if (event.key === 'Escape' && expanded) { event.preventDefault(); event.stopPropagation(); setOpen(false); return }
    if (['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) {
      event.preventDefault()
      if (!expanded) show(event.key === 'End' ? enabled.at(-1) : event.key === 'Home' ? enabled[0] : undefined)
      else setActive(index => event.key === 'Home' ? enabled[0] : event.key === 'End' ? enabled[enabled.length - 1] :
        enabled[(enabled.indexOf(index) + (event.key === 'ArrowDown' ? 1 : -1) + enabled.length) % enabled.length])
      return
    }
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault()
      if (expanded) choose(active); else show()
      return
    }
    if (event.key.length === 1 && !event.ctrlKey && !event.metaKey && !event.altKey) {
      const now = Date.now()
      search.current = { text: (now - search.current.time < 700 ? search.current.text : '') + event.key, time: now }
      const normalize = (text: string) => text.toLocaleLowerCase('vi').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd')
      const found = options.findIndex(option => !option.disabled && normalize(option.label).startsWith(normalize(search.current.text)))
      if (found >= 0) { event.preventDefault(); setActive(found); setOpen(true) }
    }
  }
  const control = <>
    <button ref={node => { trigger.current = node; if (typeof triggerRef === 'function') triggerRef(node); else if (triggerRef) triggerRef.current = node }}
      id={triggerId} type="button" value={value} className={`ui-dropdown-trigger ${className}`} role="combobox" disabled={disabled || !enabled.length}
      aria-labelledby={label ? `${triggerId}-label ${triggerId}-value` : undefined} aria-label={ariaLabel} aria-required={required || undefined}
      aria-invalid={invalid} aria-describedby={describedBy} aria-controls={listId} aria-haspopup="listbox" aria-expanded={expanded}
      aria-activedescendant={expanded ? `${listId}-${active}` : undefined} onKeyDown={keyDown}
      onBlur={() => setOpen(false)} onClick={() => expanded ? setOpen(false) : show()}>
      <span id={`${triggerId}-value`}>{options[selected]?.label || 'Chọn một giá trị'}</span>
      <svg className="ui-dropdown-chevron" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
    </button>
    {name && <input type="hidden" name={name} value={value} disabled={disabled} />}
    {expanded && createPortal(<div ref={menu} id={listId} role="listbox" popover="manual" aria-labelledby={label ? `${triggerId}-label` : triggerId} className="ui-dropdown-menu" style={position}
      onPointerDown={event => event.preventDefault()}>
      {options.map((option, index) => <div key={option.value} id={`${listId}-${index}`} data-value={option.value} role="option" aria-selected={option.value === value} aria-disabled={option.disabled || undefined}
        className={`ui-dropdown-option${active === index ? ' is-active' : ''}`} onPointerMove={() => { if (!option.disabled) setActive(index) }} onClick={() => choose(index)}>
        <span>{option.label}</span>
        {option.value === value && <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true"><path d="m5 12 4 4L19 6" /></svg>}
      </div>)}
    </div>, trigger.current?.closest('dialog') || document.body)}
  </>
  return label ? <div className="ui-field ui-dropdown-field"><label id={`${triggerId}-label`} htmlFor={triggerId}>{label}{required && <span className="ui-required" aria-hidden="true"> *</span>}</label>{control}</div> : control
}
