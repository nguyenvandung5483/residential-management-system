import type { ComponentProps } from 'react'

type Props = ComponentProps<'button'> & { variant?: 'primary' | 'secondary' | 'ghost' | 'danger'; busy?: boolean; busyLabel?: string }

export function Button({ variant = 'primary', busy = false, busyLabel = 'Đang xử lý…', disabled, type = 'button', className = '', children, 'aria-busy': ariaBusy, ...props }: Props) {
  return <button {...props} type={type} className={`ui-button ui-button--${variant} ${className}`}
    disabled={disabled || busy} aria-busy={busy || ariaBusy}>{busy ? busyLabel : children}</button>
}
