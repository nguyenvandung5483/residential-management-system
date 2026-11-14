import type { ComponentProps } from 'react'

type Props = ComponentProps<'button'> & { variant?: 'primary' | 'secondary' | 'danger'; busy?: boolean; busyLabel?: string }

export function Button({ variant = 'primary', busy = false, busyLabel = 'Đang xử lý…', disabled, type = 'button', className = '', children, ...props }: Props) {
  return <button {...props} type={type} className={`ui-button ui-button--${variant} ${className}`}
    disabled={disabled || busy} aria-busy={busy || undefined}>{busy ? busyLabel : children}</button>
}
