import { useId } from 'react'
import type { ComponentProps, ReactNode } from 'react'

type Props = ComponentProps<'input'> & { label: ReactNode; labelAction?: ReactNode; error?: string; hint?: string; endAdornment?: ReactNode; fieldClassName?: string }

export function Input({ label, labelAction, error, hint, endAdornment, fieldClassName = '', id, className = '', 'aria-describedby': describedBy, ...props }: Props) {
  const generatedId = useId()
  const inputId = id || generatedId
  const description = [describedBy, hint && `${inputId}-hint`, error && `${inputId}-error`].filter(Boolean).join(' ') || undefined
  const labelElement = <label htmlFor={inputId}>{label}{props.required && <span className="ui-required" aria-hidden="true"> *</span>}</label>
  return <div className={`ui-field ${fieldClassName}`}>
    {labelAction ? <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px' }}>{labelElement}{labelAction}</div> : labelElement}
    <div className="ui-input-control">
      <input {...props} id={inputId} className={`ui-input ${endAdornment ? 'ui-input--adorned' : ''} ${className}`}
        aria-invalid={error ? true : props['aria-invalid']} aria-describedby={description} />
      {endAdornment}
    </div>
    {hint && <p id={`${inputId}-hint`} className="ui-hint">{hint}</p>}
    {error && <p id={`${inputId}-error`} className="field-error" role="alert">{error}</p>}
  </div>
}
