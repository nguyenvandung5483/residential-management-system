const baseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

// Responses started before an auth transition must not revoke a newer login.
let sessionRevision = 0
export function beginSessionTransition() { return ++sessionRevision }
export function getSessionRevision() { return sessionRevision }
export function isCurrentSessionTransition(revision: number) { return revision === sessionRevision }

type ApiErrorBody = {
  code?: string
  message?: string
  fieldErrors?: Record<string, string>
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const requestSessionRevision = sessionRevision
  let response: Response
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json')
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  try {
    response = await fetch(`${baseUrl}${path}`, {
      ...options,
      headers,
      credentials: 'include',
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') throw error
    throw new ApiError(0, 'NETWORK_ERROR', 'Không kết nối được máy chủ. Vui lòng kiểm tra backend và thử lại.')
  }
  if (!response.ok) {
    const body = await response.json().catch(() => ({})) as ApiErrorBody
    if (response.status === 401 && body.code === 'UNAUTHENTICATED' && isCurrentSessionTransition(requestSessionRevision)) {
      window.dispatchEvent(new Event('auth:expired'))
    }
    throw new ApiError(response.status, body.code || 'HTTP_ERROR',
      body.message || 'Không tải được dữ liệu. Vui lòng thử lại.', body.fieldErrors)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}
