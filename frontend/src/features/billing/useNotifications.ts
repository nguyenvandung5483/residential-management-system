import { useCallback, useEffect, useMemo, useState, useSyncExternalStore } from 'react'
import { useAuth } from '../auth/hooks/AuthProvider'
import { loadNotifications } from './notifications'
import type { InboxItem } from './notifications'

const READ_EVENT = 'bluemoon:notifications-read'
function subscribe(listener: () => void) {
  window.addEventListener(READ_EVENT, listener)
  window.addEventListener('storage', listener)
  return () => { window.removeEventListener(READ_EVENT, listener); window.removeEventListener('storage', listener) }
}
export function useNotifications() {
  const { user } = useAuth()
  const key = user ? `${user.id}:${user.username}:${user.role}` : ''
  const storageKey = `bluemoon:notification-reads:${key}`
  const [state, setState] = useState<{ key: string; items: InboxItem[]; loading: boolean; warning: string }>({ key: '', items: [], loading: true, warning: '' })
  const [attempt, setAttempt] = useState(0)
  const [readError, setReadError] = useState('')
  const readJson = useSyncExternalStore(subscribe, () => { try { return localStorage.getItem(storageKey) || '[]' } catch { return '[]' } }, () => '[]')
  const readIds = useMemo(() => { try { const value: unknown = JSON.parse(readJson); return new Set<string>(Array.isArray(value) ? value.filter((item): item is string => typeof item === 'string') : []) } catch { return new Set<string>() } }, [readJson])
  useEffect(() => {
    if (!user) return
    let active = true
    const refresh = () => { void loadNotifications(user).then(result => { if (active) setState({ key, ...result, loading: false }) }).catch(cause => { if (active) setState(previous => ({ key, items: previous.key === key ? previous.items : [], loading: false, warning: cause instanceof Error ? cause.message : 'Không tải được thông báo.' })) }) }
    refresh()
    const timer = window.setInterval(refresh, 60000)
    window.addEventListener('focus', refresh)
    window.addEventListener('vehicle-requests:changed', refresh)
    return () => { active = false; window.clearInterval(timer); window.removeEventListener('focus', refresh); window.removeEventListener('vehicle-requests:changed', refresh) }
  }, [user, key, attempt])
  const markRead = useCallback((ids: string[]) => {
    if (!key) return
    try {
      let stored: unknown
      try { stored = JSON.parse(localStorage.getItem(storageKey) || '[]') } catch { stored = [] }
      const merged = new Set<string>(Array.isArray(stored) ? stored.filter((id): id is string => typeof id === 'string') : [])
      ids.forEach(id => merged.add(id))
      localStorage.setItem(storageKey, JSON.stringify([...merged].slice(-5000)))
      setReadError('')
      window.dispatchEvent(new Event(READ_EVENT))
    } catch { setReadError('Không lưu được trạng thái đã đọc trên trình duyệt này.') }
  }, [key, storageKey])
  const items = state.key === key ? state.items : []
  return { items, loading: state.key !== key || state.loading, warning: readError || (state.key === key ? state.warning : ''),
    unreadCount: items.filter(item => !readIds.has(item.id)).length, isUnread: (id: string) => !readIds.has(id), markRead,
    markAllRead: () => markRead(items.map(item => item.id)), refresh: () => setAttempt(value => value + 1) }
}
