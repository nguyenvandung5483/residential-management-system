import { useLayoutEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { createPortal } from 'react-dom'

/** Replaces the routed workspace while keeping the page's draft and shell mounted. */
export function WorkspacePage({ children }: { children: ReactNode }) {
  const [host, setHost] = useState<HTMLElement | null>(null)
  useLayoutEffect(() => {
    const target = document.getElementById('workspace-page')
    const scroll = document.getElementById('main-content')
    const previousTop = scroll?.scrollTop || 0
    const previousRoute = window.location.pathname + window.location.search
    setHost(target)
    scroll?.scrollTo(0, 0)
    return () => {
      // The underlying page becomes visible after the portal is removed in the commit.
      requestAnimationFrame(() => {
        if (window.location.pathname + window.location.search === previousRoute) scroll?.scrollTo(0, previousTop)
      })
    }
  }, [])
  return host ? createPortal(children, host) : children
}
