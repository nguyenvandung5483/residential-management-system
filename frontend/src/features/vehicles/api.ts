import { api } from '../../lib/api'
export async function vehicleMutation<T>(path: string, body: unknown, method = 'POST') {
  const token = await api<{ headerName: string; token: string }>('/auth/csrf')
  return api<T>(path, { method, headers: { [token.headerName]: token.token }, body: JSON.stringify(body) })
}
