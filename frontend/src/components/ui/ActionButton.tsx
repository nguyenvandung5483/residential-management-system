import type { ComponentProps } from 'react'
import { Button } from './Button'
import { AppIcon } from './AppIcon'
import type { IconName } from './AppIcon'
import { Tooltip } from './Tooltip'

type Tone = 'primary' | 'permission' | 'success' | 'warning' | 'danger' | 'neutral'
const actions = {
  view: ['eye', 'primary'], edit: ['pencil', 'primary'], role: ['role', 'permission'],
  lock: ['lock', 'danger'], unlock: ['unlock', 'success'], key: ['key', 'warning'],
  createUser: ['createUser', 'primary'], addMember: ['addMember', 'primary'], moveOut: ['moveOut', 'danger'],
  delete: ['delete', 'danger'], approve: ['approve', 'success'], reject: ['reject', 'danger'],
  cancel: ['reject', 'neutral'],
  history: ['history', 'neutral'], search: ['search', 'neutral'], filter: ['filter', 'neutral'],
  clearFilters: ['clearFilters', 'neutral'], refresh: ['refresh', 'neutral'], logout: ['logout', 'neutral'],
  settings: ['settings', 'neutral'], qr: ['qr', 'primary'], cash: ['cash', 'success'], invoice: ['invoice', 'primary'],
  addApartment: ['building', 'primary'], more: ['more', 'neutral'], back: ['back', 'neutral'], close: ['close', 'neutral'],
} satisfies Record<string, readonly [IconName, Tone]>
export type ActionName = keyof typeof actions
type Props = ComponentProps<typeof Button> & { action: ActionName }

export function ActionButton({ action, className = '', children, ...props }: Props) {
  const [icon, tone] = actions[action]
  return <Button variant="secondary" {...props} className={`ui-action-button ui-action--${tone} ${className}`}>
    <AppIcon name={icon} />{children}
  </Button>
}

export function IconButton({ label, title, children, disabled, busy, className = '', ...props }: Props & { label: string }) {
  return <Tooltip label={title || label} disabled={disabled || busy}>
    <ActionButton {...props} disabled={disabled} busy={busy} className={`ui-icon-button ${className}`} aria-label={label} title={title || label}>
      <span className="ui-visually-hidden">{children || label}</span>
    </ActionButton>
  </Tooltip>
}
