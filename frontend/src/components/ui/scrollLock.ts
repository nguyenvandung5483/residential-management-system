// A counted lock supports dialogs opened from another dialog without unlocking its background.
const locks = new WeakMap<HTMLElement, { count: number; overflow: string }>()

export function lockScroll(element: HTMLElement) {
  let lock = locks.get(element)
  if (!lock) {
    lock = { count: 0, overflow: element.style.overflow }
    locks.set(element, lock)
    element.style.overflow = 'hidden'
  }
  lock.count++
  let released = false
  return () => {
    if (released) return
    released = true
    if (--lock.count === 0) {
      element.style.overflow = lock.overflow
      locks.delete(element)
    }
  }
}
