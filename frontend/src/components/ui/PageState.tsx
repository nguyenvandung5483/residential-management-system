import { ActionButton } from './ActionButton'

type Props = { kind: 'loading' | 'empty' | 'error'; title?: string; description?: string; onRetry?: () => void }

export function PageState({ kind, title, description, onRetry }: Props) {
  return <div className={`ui-page-state ui-page-state--${kind}`} role={kind === 'error' ? 'alert' : 'status'} aria-busy={kind === 'loading' || undefined}>
    {kind === 'loading' && <span className="ui-spinner" aria-hidden="true" />}
    <p className="ui-state-title">{title || (kind === 'loading' ? 'Đang tải dữ liệu…' : kind === 'empty' ? 'Chưa có dữ liệu' : 'Không tải được dữ liệu')}</p>
    {description && <p className="ui-state-description">{description}</p>}
    {kind === 'error' && onRetry && <ActionButton action="refresh" onClick={onRetry}>Thử lại</ActionButton>}
  </div>
}
