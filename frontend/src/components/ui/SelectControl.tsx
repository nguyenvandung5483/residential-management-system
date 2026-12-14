import { Children, isValidElement, useId, useRef, useState } from 'react'
import type { ComponentProps, ReactNode, Ref } from 'react'
import { DropdownSelect } from './DropdownSelect'
import type { DropdownOption } from './DropdownSelect'

type ValueEvent = { target: { value: string }; currentTarget: { value: string } }
type Props = Omit<ComponentProps<'select'>, 'onChange' | 'ref' | 'value' | 'defaultValue' | 'multiple' | 'size' | 'onMouseDown'> & {
  onMouseDown?: ComponentProps<'button'>['onMouseDown'];
  value?: string | number; defaultValue?: string | number; onChange?: (event: ValueEvent) => void; ref?: Ref<HTMLButtonElement>
}

function optionText(children: ReactNode): string {
  return Children.toArray(children).map(child => isValidElement<{children?: ReactNode}>(child) ? optionText(child.props.children) : String(child)).join('')
}
function optionsFrom(children: ReactNode): DropdownOption[] {
  return Children.toArray(children).flatMap(child => {
    if (!isValidElement<{value?: string | number; disabled?: boolean; children?: ReactNode}>(child)) return []
    if (child.type !== 'option') return optionsFrom(child.props.children)
    const label = optionText(child.props.children).replace(/\s+/g, ' ').trim()
    return [{ value: String(child.props.value ?? label), label, disabled: child.props.disabled }]
  })
}

// Keeps existing select value handlers and option markup; renders the shared dropdown.
export function SelectControl({ id, value, defaultValue, onChange, ref, children, disabled, required, name, className, style, onMouseDown,
  'aria-label': ariaLabel, 'aria-invalid': invalid, 'aria-describedby': describedBy }: Props) {
  const options = optionsFrom(children)
  const button = useRef<HTMLButtonElement>(null)
  const errorId = useId()
  const [requiredError, setRequiredError] = useState(false)
  const [localValue, setLocalValue] = useState(String(defaultValue ?? options[0]?.value ?? ''))
  const selectedValue = String(value ?? localValue)
  return <>
    <DropdownSelect id={id} value={selectedValue} options={options} disabled={disabled} required={required} name={required ? undefined : name}
      className={className?.split(/\s+/).filter(token => token !== 'ui-input').join(' ')} style={style} onMouseDown={onMouseDown}
      triggerRef={node => { button.current = node; if (typeof ref === 'function') ref(node); else if (ref) ref.current = node }}
      aria-label={ariaLabel} aria-invalid={requiredError || invalid} aria-describedby={[describedBy, requiredError && errorId].filter(Boolean).join(' ') || undefined}
      onValueChange={next => { setRequiredError(false); setLocalValue(next); onChange?.({ target: { value: next }, currentTarget: { value: next } }) }} />
    {required && <select hidden aria-hidden="true" tabIndex={-1} required disabled={disabled} name={name} value={selectedValue} onChange={() => {}}
      onInvalid={event => { event.preventDefault(); setRequiredError(true); button.current?.focus() }}>
      {options.map(option => <option key={option.value} value={option.value} disabled={option.disabled}>{option.label}</option>)}
    </select>}
    {requiredError && <span id={errorId} className="field-error" role="alert">Vui lòng chọn một giá trị.</span>}
  </>
}
