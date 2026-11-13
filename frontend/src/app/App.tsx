import { useEffect, useState } from 'react'
import { api } from '../lib/api'

type Overview = {
  application: string
  database: string
  totalUsers: number
  activeUsers: number
  roles: { role: string; count: number }[]
}

export function App() {
  const [data, setData] = useState<Overview | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<Overview>('/dev/overview', { signal: controller.signal })
      .then(setData)
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu.')
        }
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  return (
    <main className="shell">
      <header className="brand"><span className="brand-mark">B</span> BlueMoon</header>
      <section className="intro">
        <p className="eyebrow">QUẢN LÝ CHUNG CƯ</p>
        <h1>Một khởi đầu rõ ràng<br />cho ngôi nhà chung.</h1>
        <p className="description">Nền tảng quản lý căn hộ, cư dân và các khoản thu của BlueMoon.</p>
      </section>
      <section className="panel" aria-labelledby="status-title" aria-busy={loading}>
        <div className="panel-heading">
          <div><p className="eyebrow">MÔI TRƯỜNG PHÁT TRIỂN</p><h2 id="status-title">Kết nối hệ thống</h2></div>
          <span className={`status ${error ? 'status-error' : ''}`}>{loading ? 'Đang kiểm tra' : error ? 'Cần kiểm tra' : 'Đã kết nối'}</span>
        </div>
        {loading ? <p role="status">Đang đọc dữ liệu từ máy chủ…</p> : error ? (
          <div className="error" role="alert">
            <p>{error}</p>
            <p className="muted">Trang kiểm tra dữ liệu hoạt động khi backend chạy với profile dev.</p>
            <button onClick={() => setAttempt(value => value + 1)}>Thử lại</button>
          </div>
        ) : data && (
          <>
            <div className="stats">
              <article><span>Database</span><strong>{data.database}</strong><small>Đã đọc dữ liệu thực</small></article>
              <article><span>Tài khoản</span><strong>{data.totalUsers}</strong><small>{data.activeUsers} đang hoạt động</small></article>
              <article><span>Vai trò</span><strong>{data.roles.length}</strong><small>{data.roles.map(item => `${item.role}: ${item.count}`).join(' · ')}</small></article>
            </div>
            <p className="footnote">Dữ liệu được đọc qua Spring Boot từ MySQL. Đây là trang kiểm tra nền tảng trước khi xây dựng các chức năng quản lý.</p>
          </>
        )}
      </section>
      <footer>BlueMoon · Phase 1</footer>
    </main>
  )
}
