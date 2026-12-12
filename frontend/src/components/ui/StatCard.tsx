import { useLayoutEffect, useRef, type ReactNode } from 'react'

type Props = { label: string; value: string; description?: string; icon: ReactNode; tone?: 'primary' | 'success' | 'neutral' | 'warning' | 'danger' | 'purple' | 'teal'; onClick?: () => void; selected?: boolean }

export function StatCard({ label, value, description, icon, tone = 'primary', onClick, selected }: Props) {
  const valueRef = useRef<HTMLParagraphElement>(null)
  useLayoutEffect(() => {
    const node = valueRef.current
    if (!node) return
    let active = true
    const fit = () => {
      if (!active) return
      node.style.fontSize = ''
      const available = node.clientWidth
      if (!available) return
      const fontSize = parseFloat(getComputedStyle(node).fontSize)
      const range = document.createRange()
      range.selectNodeContents(node)
      const width = range.getBoundingClientRect().width
      if (width > available) node.style.fontSize = `${Math.floor(fontSize * available / width * 100) / 100}px`
    }
    fit()
    const observer = new ResizeObserver(fit)
    observer.observe(node.parentElement!)
    window.addEventListener('resize', fit)
    void document.fonts.ready.then(fit)
    return () => { active = false; observer.disconnect(); window.removeEventListener('resize', fit) }
  }, [value])
  return <article className={`ui-stat-card ui-stat-card--${tone}`}>
    {onClick && <button type="button" className="ui-stat-card-trigger" aria-label={`Lọc: ${label}`} aria-pressed={selected} onClick={onClick} />}
    <span className="ui-stat-card-icon" aria-hidden="true">{icon}</span>
    <div><h3>{label}</h3><p ref={valueRef} className="ui-stat-card-value ui-stat-card-value--fit">{value}</p>
      {description && <p className="ui-stat-card-description">{description}</p>}
    </div>
  </article>
}
