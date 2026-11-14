import type { Key, ReactNode } from 'react'
import { PageState } from './PageState'

export type TableColumn<T> = { key: string; title: string; render: (row: T) => ReactNode; align?: 'left' | 'right' }
type Props<T> = { caption: string; columns: readonly TableColumn<T>[]; rows: readonly T[]; rowKey: (row: T) => Key; loading?: boolean; error?: string; onRetry?: () => void }

export function Table<T>({ caption, columns, rows, rowKey, loading, error, onRetry }: Props<T>) {
  return <div className="ui-table-region" role="region" aria-label={caption} tabIndex={0}>
    <table className="ui-table"><caption>{caption}</caption>
      <thead><tr>{columns.map(column => <th key={column.key} scope="col" className={`ui-align-${column.align || 'left'}`}>{column.title}</th>)}</tr></thead>
      <tbody>{loading || error || !rows.length
        ? <tr><td colSpan={columns.length}><PageState kind={loading ? 'loading' : error ? 'error' : 'empty'} description={error} onRetry={onRetry} /></td></tr>
        : rows.map(row => <tr key={rowKey(row)}>{columns.map(column => <td key={column.key} className={`ui-align-${column.align || 'left'}`}>{column.render(row)}</td>)}</tr>)}</tbody>
    </table>
  </div>
}
