import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { AppIcon } from '../../../components/ui/AppIcon'
import { useEffect, useState } from 'react'
import { api } from '../../../lib/api'
import { formatDate, formatDateTime } from '../../../lib/format'
import { Table } from '../../../components/ui/Table'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Modal } from '../../../components/ui/Modal'
import { PageState } from '../../../components/ui/PageState'
import {
  EVENT_TYPE_LABELS,
  EVENT_TYPE_TONES,
  GENDER_LABELS,
  REGISTRATION_TYPE_LABELS,
} from '../../residents/types'
import type { Gender, RegistrationType, ResidenceEvent } from '../../residents/types'

const SNAPSHOT_LABELS: Record<string, string> = {
  userId: 'Mã tài khoản',
  username: 'Tên đăng nhập',
  representative: 'Chủ hộ',
  members: 'Thành viên',
  residentId: 'Mã nhân khẩu',
  householdId: 'Mã hộ',
  apartmentId: 'Mã căn hộ',
  apartmentCode: 'Căn hộ',
  registrationId: 'Mã đăng ký cư trú',
  registrationType: 'Loại đăng ký',
  status: 'Trạng thái',
  startDate: 'Ngày bắt đầu',
  endDate: 'Ngày kết thúc',
  addressOrDestination: 'Địa chỉ / Nơi đến',
  fullName: 'Họ và tên',
  birthDate: 'Ngày sinh',
  gender: 'Giới tính',
  relationship: 'Quan hệ với chủ hộ',
  phone: 'Số điện thoại',
  identityNumber: 'Số CCCD',
  active: 'Trạng thái hoạt động',
  note: 'Ghi chú',
  moveInDate: 'Ngày chuyển vào',
  moveOutDate: 'Ngày chuyển đi',
  representativeResidentId: 'Mã chủ hộ',
  representativeName: 'Tên chủ hộ',
  previousHeadId: 'Chủ hộ cũ (ID)',
  previousHeadName: 'Chủ hộ cũ',
  newHeadId: 'Chủ hộ mới (ID)',
  newHeadName: 'Chủ hộ mới',
  previousHeadMoveOut: 'Chủ hộ cũ rời hộ',
  previousHeadRelationship: 'Quan hệ mới của chủ hộ cũ',
  newHeadUsername: 'Tài khoản chủ hộ mới',
  accountUsername: 'Tài khoản cư dân',
  accountActive: 'Trạng thái tài khoản',
  memberCount: 'Số thành viên',
}

const REGISTRATION_STATUS_TEXT: Record<string, string> = {
  ACTIVE: 'Đang mở',
  ENDED: 'Đã kết thúc',
  CANCELLED: 'Đã hủy',
}

function formatSnapshotValue(key: string, value: unknown): string {
  if (value === null || value === undefined || value === '') return 'Không có'
  if (typeof value === 'boolean') return value ? 'Có / Đang hoạt động' : 'Không / Đã dừng'
  if (key === 'gender' && typeof value === 'string' && value in GENDER_LABELS) {
    return GENDER_LABELS[value as Gender]
  }
  if (key === 'registrationType' && typeof value === 'string' && value in REGISTRATION_TYPE_LABELS) {
    return REGISTRATION_TYPE_LABELS[value as RegistrationType]
  }
  if (key === 'status' && typeof value === 'string' && value in REGISTRATION_STATUS_TEXT) {
    return REGISTRATION_STATUS_TEXT[value]
  }
  if (key === 'relationship' && value === 'HEAD') return 'Chủ hộ'
  if ((key.endsWith('Date') || key === 'birthDate') && typeof value === 'string') {
    return formatDate(value)
  }
  return String(value)
}

function snapshotFields(value: unknown, key = '', prefix = ''): Array<[string, string]> {
  const label = SNAPSHOT_LABELS[key] || key
  const path = prefix && label ? `${prefix} — ${label}` : prefix || label
  if (Array.isArray(value) && value.length) {
    return value.flatMap((item, index) => snapshotFields(item, '', `${path} ${index + 1}`))
  }
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    const entries = Object.entries(value)
    if (entries.length) {
      return entries.flatMap(([childKey, childValue]) => snapshotFields(childValue, childKey, path))
    }
  }
  return [[path, Array.isArray(value) ? 'Không có' : formatSnapshotValue(key, value)]]
}

function parseSnapshot(raw: string | null): { fields: Array<[string, string]> | null; rawText: string | null } {
  if (!raw) return { fields: null, rawText: null }
  try {
    const parsed = JSON.parse(raw) as unknown
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      const entries = snapshotFields(parsed)
      return { fields: entries, rawText: null }
    }
  } catch {
    // Fallback to raw display when snapshot is plain text
  }
  return { fields: null, rawText: raw }
}

function SnapshotPanel({ title, raw }: { title: string; raw: string | null }) {
  const parsed = parseSnapshot(raw)
  return (
    <div className="event-snapshot-box">
      <h3>{title}</h3>
      {!raw ? (
        <p className="ui-hint">Không có dữ liệu.</p>
      ) : parsed.fields ? (
        <dl className="event-snapshot-list">
          {parsed.fields.map(([label, val]) => (
            <div key={label}>
              <dt>{label}</dt>
              <dd>{val}</dd>
            </div>
          ))}
        </dl>
      ) : (
        <pre className="event-snapshot-raw">{parsed.rawText}</pre>
      )}
    </div>
  )
}

type ListProps = {
  events: ResidenceEvent[]
  loading: boolean
  error: string
  onRetry: () => void
  emptyTitle?: string
  emptyDescription?: string
  showResident?: boolean
  showApartment?: boolean
  compact?: boolean
}

export function ResidenceEventsList({
  events,
  loading,
  error,
  onRetry,
  emptyTitle = 'Chưa có biến động cư trú',
  emptyDescription = 'Các biến động chuyển đến, cập nhật, đổi chủ hộ hoặc chuyển đi sẽ được ghi nhận tại đây.',
  showResident = true,
  showApartment = false,
  compact = false,
}: ListProps) {
  const [selected, setSelected] = useState<ResidenceEvent | null>(null)

  if (loading) return <PageState kind="loading" title="Đang tải lịch sử biến động…" />
  if (error) return <PageState kind="error" title="Không tải được lịch sử biến động" description={error} onRetry={onRetry} />
  if (!events.length) return <PageState kind="empty" title={emptyTitle} description={emptyDescription} />

  return (
    <>
      <Table
        caption="Lịch sử biến động cư trú"
        rows={events}
        rowKey={row => row.id}
        columns={[
          {
            key: 'effectiveDate',
            title: compact ? 'Thời gian' : 'Thời điểm hiệu lực',
            render: row => row.effectiveAt ? formatDateTime(row.effectiveAt) : <>{formatDate(row.effectiveDate)}<div className="ui-hint">Chưa xác định giờ</div></>,
          },
          ...(!compact ? [{
            key: 'eventType',
            title: 'Loại biến động',
            render: (row: ResidenceEvent) => <Badge tone={EVENT_TYPE_TONES[row.eventType]}>{EVENT_TYPE_LABELS[row.eventType]}</Badge>,
          }] : []),
          ...(showResident
            ? [{
                key: 'residentName',
                title: 'Nhân khẩu',
                render: (row: ResidenceEvent) => row.residentName || 'Toàn hộ gia đình',
              }]
            : []),
          ...(showApartment
            ? [{
                key: 'apartmentCode',
                title: 'Căn hộ',
                render: (row: ResidenceEvent) => row.apartmentCode || '—',
              }]
            : []),
          ...(compact ? [{
            key: 'eventType', title: 'Loại biến động',
            render: (row: ResidenceEvent) => <Badge tone={EVENT_TYPE_TONES[row.eventType]}><AppIcon name={row.eventType === 'MOVE_IN' ? 'addMember' : row.eventType === 'MOVE_OUT' ? 'moveOut' : 'history'} />{EVENT_TYPE_LABELS[row.eventType]}</Badge>,
          }] : []),
          {
            key: 'reason',
            title: compact ? 'Chi tiết' : 'Lý do',
            render: row => <span className="event-reason-cell">{row.reason}</span>,
          },
          ...(!compact ? [{
            key: 'recordedByName',
            title: 'Người ghi nhận',
            render: (row: ResidenceEvent) => (
              <div className="event-recorder-cell">
                <span>{row.recordedByName}</span>
                <small>{formatDateTime(row.recordedAt)}</small>
              </div>
            ),
          }] : []),
          {
            key: 'snapshot',
            title: compact ? '' : 'Chi tiết',
            render: row => compact ? (
              <IconButton action="view" label="Xem chi tiết biến động" tooltipLabel="Xem chi tiết biến động" onClick={() => setSelected(row)} />
            ) : (row.beforeSnapshot || row.afterSnapshot) ? (
              <ActionButton action="view" variant="secondary" onClick={() => setSelected(row)}>Xem đối chiếu</ActionButton>
            ) : '—',
          },
        ]}
      />

      {selected && (
        <Modal open title={`Chi tiết biến động — ${EVENT_TYPE_LABELS[selected.eventType]}`} onClose={() => setSelected(null)}>
          <div className="resident-modal-context">
            <strong>{selected.residentName || 'Biến động cấp hộ gia đình'}</strong>
            <span>Ngày hiệu lực: {formatDate(selected.effectiveDate)}</span>
            <span>Giờ hiệu lực: {selected.effectiveAt ? formatDateTime(selected.effectiveAt) : 'Chưa xác định'}</span>
            <span>Người ghi nhận: {selected.recordedByName} ({formatDateTime(selected.recordedAt)})</span>
          </div>
          <p className="event-detail-reason"><strong>Lý do:</strong> {selected.reason}</p>
          <div className="event-snapshot-grid">
            <SnapshotPanel title="Trước biến động" raw={selected.beforeSnapshot} />
            <SnapshotPanel title="Sau biến động" raw={selected.afterSnapshot} />
          </div>
          <div className="ui-modal-actions">
            <Button onClick={() => setSelected(null)}>Đóng</Button>
          </div>
        </Modal>
      )}
    </>
  )
}

type SectionProps = {
  title: string
  endpoint: string
  reloadKey?: number
  showResident?: boolean
  showApartment?: boolean
  emptyDescription?: string
}

export function ResidenceEventsSection({
  title,
  endpoint,
  reloadKey = 0,
  showResident = true,
  showApartment = false,
  emptyDescription,
}: SectionProps) {
  const [events, setEvents] = useState<ResidenceEvent[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<ResidenceEvent[]>(endpoint, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setEvents(result) })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được lịch sử biến động.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [endpoint, reloadKey, attempt])

  return (
    <section className="panel">
      <header className="panel-heading">
        <h2>{title}</h2>
      </header>
      <ResidenceEventsList
        events={events}
        loading={loading}
        error={error}
        onRetry={() => setAttempt(n => n + 1)}
        showResident={showResident}
        showApartment={showApartment}
        emptyDescription={emptyDescription}
      />
    </section>
  )
}

export function ResidentEventsModal({
  residentId,
  residentName,
  onClose,
}: {
  residentId: string
  residentName: string
  onClose: () => void
}) {
  const [events, setEvents] = useState<ResidenceEvent[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<ResidenceEvent[]>(`/residents/${residentId}/events`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setEvents(result) })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được lịch sử cư trú.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [residentId, attempt])

  return (
    <Modal open title={`Lịch sử biến động — ${residentName}`} onClose={onClose}>
      <div className="resident-modal-context">
        <strong>{residentName}</strong>
        <span>Toàn bộ lịch sử biến động cư trú của nhân khẩu</span>
      </div>
      <ResidenceEventsList
        events={events}
        loading={loading}
        error={error}
        onRetry={() => setAttempt(n => n + 1)}
        showResident={false}
        showApartment
        emptyDescription="Chưa có biến động cư trú nào được ghi nhận cho nhân khẩu này."
      />
      <div className="ui-modal-actions">
        <Button onClick={onClose}>Đóng</Button>
      </div>
    </Modal>
  )
}
