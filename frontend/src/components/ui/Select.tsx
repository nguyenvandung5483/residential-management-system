import { useId } from 'react'
import type { ComponentProps } from 'react'
import { SelectControl } from './SelectControl'

type Props = ComponentProps<typeof SelectControl> & { label: string; hint?: string; error?: string; fieldClassName?: string }

export function Select({ label, hint, error, fieldClassName = '', id, className = '', children, 'aria-describedby': describedBy, ...props }: Props) {
  const generatedId = useId()
  const selectId = id || generatedId
  const description = [describedBy, hint && `${selectId}-hint`, error && `${selectId}-error`].filter(Boolean).join(' ') || undefined
  return <div className={`ui-field ${fieldClassName}`}>
    <label htmlFor={selectId}>{label}{props.required && <span className="ui-required" aria-hidden="true"> *</span>}</label>
    <SelectControl {...props} id={selectId} className={className} aria-invalid={error ? true : props['aria-invalid']} aria-describedby={description}>{children}</SelectControl>
    {hint && <p id={`${selectId}-hint`} className="ui-hint">{hint}</p>}
    {error && <p id={`${selectId}-error`} className="field-error" role="alert">{error}</p>}
  </div>
}
