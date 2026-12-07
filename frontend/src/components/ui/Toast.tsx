import { IconButton } from './ActionButton'
import './toast.css'

export function Toast({ message, onClose }: { message: string; onClose: () => void }) {
  if (!message.trim()) return null
  return <div className="ui-toast">
    <span role="status" aria-live="polite" aria-atomic="true">{message}</span>
    <IconButton action="close" label="Đóng thông báo" tooltipLabel="Đóng thông báo" onClick={onClose} />
  </div>
}
