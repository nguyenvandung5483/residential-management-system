import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { api } from '../../../lib/api'
import { Table } from '../../../components/ui/Table'
import type { TableColumn } from '../../../components/ui/Table'
import { Pagination } from '../../../components/ui/Pagination'

type RecordPage<T> = { items: T[]; totalElements: number }

export function HouseholdRecords<T extends { id: string }>({ title, endpoint, columns, actions }: {
  title: string; endpoint: string; columns: TableColumn<T>[]; actions?: ReactNode
}) {
  const [data, setData] = useState<RecordPage<T> | null>(null)
  const [page, setPage] = useState(1)
  const [attempt, setAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null)
    api<RecordPage<T>>(`${endpoint}${endpoint.includes('?') ? '&' : '?'}page=${page - 1}&size=20`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu của hộ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [endpoint, page, attempt])
  return <section className="panel">
    <div className="panel-heading"><h2>{title}{data ? ` (${data.totalElements})` : ''}</h2>{actions}</div>
    <Table caption={title} rows={data?.items || []} rowKey={row => row.id} columns={columns} loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)} />
    {data && data.totalElements > 20 && <Pagination page={page} pageSize={20} total={data.totalElements} onPageChange={setPage} />}
  </section>
}
