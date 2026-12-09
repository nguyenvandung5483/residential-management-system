import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { ActionButton } from '../../components/ui/ActionButton'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Input } from '../../components/ui/Input'
import { DataTableCard, FilterBar, ListPageLayout, RowActions, SearchInput } from '../../components/ui/ListPageLayout'
import { ConfirmDialog, Modal } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { Pagination } from '../../components/ui/Pagination'
import { Select } from '../../components/ui/Select'

import { Table } from '../../components/ui/Table'
import { Toast } from '../../components/ui/Toast'
import { api } from '../../lib/api'
import { formatDate, formatDateTime, formatMoney } from '../../lib/format'
import { useAuth } from '../auth/hooks/AuthProvider'
import { ReceiptDetailModal } from '../receipts/components/ReceiptDetailModal'
import type { Receipt, ReceiptPage } from '../receipts/types'
import '../receipts/receipts.css'
import './donation-campaigns.css'

type Campaign = {
  id: number
  code: string
  name: string
  purpose: string
  startsOn: string
  endsOn: string
  status: 'OPEN' | 'CLOSED'
  revision: number
}

type CampaignPage = {
  items: Campaign[]
  totalPages: number
  totalElements: number
  page: number
  size: number
}

type HouseholdOption = {
  id: string
  apartment: { code: string }
  representative: { fullName: string } | null
}


function todayLocalIso(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

export function DonationCampaignsPage() {
  const { user } = useAuth()
  const manage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const [params, setParams] = useSearchParams()

  const q = params.get('q') || ''
  const statusFilter = manage ? (params.get('status') || '') : 'OPEN'
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0))

  const [queryInput, setQueryInput] = useState(q)
  const [data, setData] = useState<CampaignPage | null>(null)
  const [households, setHouseholds] = useState<HouseholdOption[]>([])
  const [householdsLoading, setHouseholdsLoading] = useState(false)
  const [householdsError, setHouseholdsError] = useState('')
  const [householdsAttempt, setHouseholdsAttempt] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  const [myDonations, setMyDonations] = useState<ReceiptPage | null>(null)
  const [myLoading, setMyLoading] = useState(!manage)
  const [myError, setMyError] = useState('')
  const [myAttempt, setMyAttempt] = useState(0)

  const [editor, setEditor] = useState<Campaign | null | false>(false)
  const [form, setForm] = useState({ code: '', name: '', purpose: '', startsOn: todayLocalIso(), endsOn: todayLocalIso() })
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)

  const [donateTarget, setDonateTarget] = useState<Campaign | null>(null)
  const [donateForm, setDonateForm] = useState({ householdId: '', amount: '', note: '' })
  const [donateError, setDonateError] = useState('')
  const [donating, setDonating] = useState(false)

  const [closeTarget, setCloseTarget] = useState<Campaign | null>(null)
  const [closing, setClosing] = useState(false)


  const [createdReceipt, setCreatedReceipt] = useState<{ id: string; code: string; amount: number } | null>(null)
  const [detailReceiptId, setDetailReceiptId] = useState<string | null>(null)
  const [notice, setNotice] = useState('')

  useEffect(() => { setQueryInput(q) }, [q])

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    const search = new URLSearchParams({
      status: statusFilter,
      q,
      page: String(page),
      size: '20',
    })
    api<CampaignPage>(`/donation-campaigns?${search}`, { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) setData(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được danh sách đợt đóng góp.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [q, statusFilter, page, attempt])

  useEffect(() => {
    if (!manage || !donateTarget) return
    const controller = new AbortController()
    setHouseholdsLoading(true)
    setHouseholdsError('')
    setHouseholds([])
    async function loadHouseholds() {
      const items: HouseholdOption[] = []
      let totalPages = 1
      for (let householdPage = 0; householdPage < totalPages; householdPage++) {
        const result = await api<{ items: HouseholdOption[]; totalPages: number }>(`/households?active=true&page=${householdPage}&size=100&sort=moveInDate,desc`, { signal: controller.signal })
        if (controller.signal.aborted) return
        items.push(...result.items)
        totalPages = result.totalPages
      }
      setHouseholds(items)
    }
    void loadHouseholds()
      .catch(cause => {
        if (!controller.signal.aborted) setHouseholdsError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ gia đình.')
      })
      .finally(() => { if (!controller.signal.aborted) setHouseholdsLoading(false) })
    return () => controller.abort()
  }, [manage, donateTarget, householdsAttempt])

  useEffect(() => {
    if (manage) return
    const controller = new AbortController()
    setMyLoading(true)
    setMyError('')
    api<ReceiptPage>('/receipts?receiptType=DONATION&page=0&size=20&sort=paidAt,desc', {
      signal: controller.signal,
    })
      .then(result => {
        if (!controller.signal.aborted) setMyDonations(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setMyError(cause instanceof Error ? cause.message : 'Không tải được lịch sử đóng góp của hộ.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setMyLoading(false)
      })
    return () => controller.abort()
  }, [manage, myAttempt])

  function updateFilters(patch: Record<string, string>) {
    setParams(current => {
      const next = new URLSearchParams(current)
      for (const [k, v] of Object.entries(patch)) {
        if (v) next.set(k, v)
        else next.delete(k)
      }
      if (!('page' in patch)) next.delete('page')
      return next
    })
  }

  function submitSearch(event: FormEvent) {
    event.preventDefault()
    updateFilters({ q: queryInput.trim(), page: '0' })
  }

  function openEditor(campaign: Campaign | null) {
    setFormError('')
    setEditor(campaign)
    const today = todayLocalIso()
    setForm({
      code: campaign?.code || '',
      name: campaign?.name || '',
      purpose: campaign?.purpose || '',
      startsOn: campaign?.startsOn || today,
      endsOn: campaign?.endsOn || today,
    })
  }

  async function saveCampaign(event: FormEvent) {
    event.preventDefault()
    if (form.startsOn && form.endsOn && form.endsOn < form.startsOn) {
      setFormError('Ngày kết thúc không được trước ngày bắt đầu.')
      return
    }
    setSaving(true)
    setFormError('')
    try {
      const existing = editor && typeof editor === 'object' ? editor : null
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/donation-campaigns${existing ? `/${existing.id}` : ''}`, {
        method: existing ? 'PUT' : 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          code: existing ? undefined : (form.code.trim() || null),
          name: form.name.trim(),
          purpose: form.purpose.trim(),
          startsOn: form.startsOn,
          endsOn: form.endsOn,
        }),
      })
      setEditor(false)
      setNotice(existing ? 'Đã cập nhật đợt đóng góp.' : 'Đã tạo đợt đóng góp mới.')
      setAttempt(n => n + 1)
    } catch (cause) {
      setFormError(cause instanceof Error ? cause.message : 'Không lưu được đợt đóng góp.')
    } finally {
      setSaving(false)
    }
  }

  function openDonate(campaign: Campaign) {
    setDonateError('')
    setHouseholdsLoading(true)
    setHouseholdsError('')
    setHouseholds([])
    setDonateTarget(campaign)
    setDonateForm({ householdId: '', amount: '', note: '' })
  }

  async function submitDonation(event: FormEvent) {
    event.preventDefault()
    if (!donateTarget) return
    if (householdsLoading || householdsError || !households.some(h => h.id === donateForm.householdId)) {
      setDonateError('Vui lòng chọn hộ gia đình đang cư trú từ danh sách đã tải.')
      return
    }
    const amountNum = Number(donateForm.amount)
    if (!donateForm.householdId) {
      setDonateError('Vui lòng chọn hộ gia đình đóng góp.')
      return
    }
    if (!Number.isInteger(amountNum) || amountNum <= 0) {
      setDonateError('Số tiền đóng góp phải là số nguyên dương (lớn hơn 0).')
      return
    }
    setDonating(true)
    setDonateError('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const created = await api<Receipt>(`/donation-campaigns/${donateTarget.id}/donations`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          householdId: Number(donateForm.householdId),
          amount: amountNum,
          note: donateForm.note.trim() || null,
        }),
      })
      setDonateTarget(null)
      setCreatedReceipt({ id: created.id, code: created.receiptCode, amount: created.amount })
      setAttempt(n => n + 1)
    } catch (cause) {
      setDonateError(cause instanceof Error ? cause.message : 'Không ghi nhận được khoản đóng góp.')
    } finally {
      setDonating(false)
    }
  }

  async function confirmClose() {
    if (!closeTarget) return
    setClosing(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(`/donation-campaigns/${closeTarget.id}/close`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
      })
      setCloseTarget(null)
      setNotice('Đã đóng đợt đóng góp.')
      setAttempt(n => n + 1)
    } catch (cause) {
      setNotice(cause instanceof Error ? cause.message : 'Không đóng được đợt đóng góp.')
      setCloseTarget(null)
    } finally {
      setClosing(false)
    }
  }

  const [sending,setSending]=useState<number|null>(null)
 async function notify(c:Campaign){if(sending!==null)return;setSending(c.id);try{const csrf=await api<{headerName:string;token:string}>('/auth/csrf');const result=await api<{emailsQueued:number}>(`/donation-campaigns/${c.id}/notify`,{method:'POST',headers:{[csrf.headerName]:csrf.token}});setNotice(result.emailsQueued?`Đã yêu cầu gửi ${result.emailsQueued} email. Xem kết quả trong lịch sử email.`:'Không có cư dân đang hoạt động có địa chỉ email.')}catch(e){setNotice(e instanceof Error?e.message:'Không gửi được thông báo.')}finally{setSending(null)}}
  const hasFilters = Boolean(q || (manage && statusFilter))

  return (
    <ListPageLayout className="donation-campaigns-page">
      <PageHeader
        title="Đóng góp tự nguyện"
        description={
          manage
            ? 'Quản lý các đợt vận động, ghi nhận đóng góp tiền mặt và theo dõi số liệu thực thu.'
            : 'Theo dõi các đợt đóng góp đang mở và lịch sử chứng từ đóng góp của hộ gia đình bạn.'
        }
        actions={
          manage ? (
            <Button onClick={() => openEditor(null)}>
              <AppIcon name="plus" />Tạo đợt đóng góp
            </Button>
          ) : undefined
        }
      />

      <DataTableCard
        title={manage ? 'Danh sách đợt đóng góp' : 'Các đợt đóng góp đang mở'}
        count={!loading && !error && data ? data.totalElements : undefined}
        countLabel="đợt"
        toolbar={
          manage ? (
            <FilterBar onSubmit={submitSearch} noValidate>
              <div className="ui-filter-fields">
                <SearchInput
                  id="campaigns-search"
                  label="Tìm kiếm"
                  maxLength={120}
                  placeholder="Mã đợt, tên đợt, mục đích…"
                  value={queryInput}
                  onChange={e => setQueryInput(e.target.value)}
                />
                <Select
                  id="campaigns-status-filter"
                  label="Trạng thái"
                  value={statusFilter}
                  onChange={e => updateFilters({ status: e.target.value, page: '0' })}
                >
                  <option value="">Tất cả trạng thái</option>
                  <option value="OPEN">Đang mở</option>
                  <option value="CLOSED">Đã đóng</option>
                </Select>
              </div>
              <div className="ui-filter-actions">
                <Button type="submit" variant="secondary">
                  <AppIcon name="search" />Tìm kiếm
                </Button>
                {hasFilters && (
                  <Button
                    type="button"
                    variant="ghost"
                    onClick={() => {
                      setQueryInput('')
                      setParams({})
                    }}
                  >
                    <AppIcon name="clearFilters" />Đặt lại
                  </Button>
                )}
              </div>
            </FilterBar>
          ) : undefined
        }
      >
        {loading && !data ? (
          <PageState kind="loading" title="Đang tải danh sách đợt đóng góp…" />
        ) : error && !data ? (
          <PageState
            kind="error"
            title="Không tải được đợt đóng góp"
            description={error}
            onRetry={() => setAttempt(n => n + 1)}
          />
        ) : !data || data.items.length === 0 ? (
          <PageState
            kind="empty"
            title={hasFilters ? 'Không tìm thấy đợt đóng góp phù hợp' : 'Chưa có đợt đóng góp nào'}
            description={
              manage
                ? 'Nhấn "Tạo đợt đóng góp" để khởi tạo đợt vận động mới.'
                : 'Hiện chưa có đợt vận động đóng góp nào đang mở.'
            }
          />
        ) : (
          <Table
            caption="Danh sách đợt đóng góp tự nguyện"
            rows={data.items}
            rowKey={c => String(c.id)}
            columns={[
              { key: 'code', title: 'Mã đợt', render: c => <strong>{c.code}</strong> },
              {
                key: 'name',
                title: 'Tên đợt & Mục đích',
                render: c => (
                  <>
                    <strong>{c.name}</strong>
                    <div className="muted">{c.purpose}</div>
                  </>
                ),
              },
              {
                key: 'dates',
                title: 'Thời gian',
                render: c => `${formatDate(c.startsOn)} – ${formatDate(c.endsOn)}`,
              },
              {
                key: 'status',
                title: 'Trạng thái',
                render: c => (
                  <Badge tone={c.status === 'OPEN' ? 'success' : 'neutral'}>
                    {c.status === 'OPEN' ? 'Đang mở' : 'Đã đóng'}
                  </Badge>
                ),
              },
              ...(manage
                ? [
                    {
                      key: 'actions',
                      title: 'Thao tác',
                      render: (c: Campaign) => (
                        <RowActions>
                          <Link className="ui-button ui-action-button ui-action--primary" to={`/receipts?${new URLSearchParams({ receiptType: 'DONATION', donationCampaignId: String(c.id), campaignName: c.name })}`}>
                            <AppIcon name="eye" /> Danh sách ủng hộ
                          </Link>
                          {c.status === 'OPEN' && (
                            <>
                              <Button variant="secondary" disabled={sending !== null} onClick={() => void notify(c)}>{sending === c.id ? 'Đang gửi…' : 'Gửi thông báo Gmail'}</Button>
                              <ActionButton action="cash" onClick={() => openDonate(c)}>
                                Ghi nhận tiền mặt
                              </ActionButton>
                              <ActionButton action="edit" onClick={() => openEditor(c)}>
                                Sửa
                              </ActionButton>
                              <ActionButton action="closePeriod" onClick={() => setCloseTarget(c)}>
                                Đóng đợt
                              </ActionButton>
                            </>
                          )}
                        </RowActions>
                      ),
                    },
                  ]
                : []),
            ]}
          />
        )}
        {!loading && !error && data && data.totalElements > 0 && (
          <Pagination
            page={data.page + 1}
            pageSize={data.size}
            total={data.totalElements}
            onPageChange={p => updateFilters({ page: String(p - 1) })}
          />
        )}
      </DataTableCard>

      {!manage && (
        <DataTableCard
          title="Lịch sử đóng góp của hộ"
          count={!myLoading && !myError && myDonations ? myDonations.totalElements : undefined}
          countLabel="khoản"
        >
          {myLoading && !myDonations ? (
            <PageState kind="loading" title="Đang tải lịch sử đóng góp…" />
          ) : myError ? (
            <PageState
              kind="error"
              title="Không tải được lịch sử đóng góp"
              description={myError}
              onRetry={() => setMyAttempt(n => n + 1)}
            />
          ) : !myDonations || myDonations.items.length === 0 ? (
            <PageState
              kind="empty"
              title="Hộ gia đình chưa có khoản đóng góp nào"
              description="Mọi khoản đóng góp tự nguyện đã xác nhận sẽ hiển thị chứng từ tại đây."
            />
          ) : (
            <Table
              caption="Lịch sử đóng góp của hộ gia đình"
              rows={myDonations.items}
              rowKey={r => r.id}
              columns={[
                { key: 'receiptCode', title: 'Mã phiếu thu', render: r => <strong>{r.receiptCode}</strong> },
                { key: 'title', title: 'Đợt đóng góp', render: r => r.title },
                { key: 'paidAt', title: 'Thời điểm thu', render: r => formatDateTime(r.paidAt) },
                {
                  key: 'amount',
                  title: 'Số tiền',
                  render: r => <span className="receipt-amount-cell">{formatMoney(r.amount)}</span>,
                },
                {
                  key: 'actions',
                  title: 'Thao tác',
                  render: r => (
                    <RowActions>
                      <ActionButton action="view" onClick={() => setDetailReceiptId(r.id)}>
                        Xem chứng từ
                      </ActionButton>
                    </RowActions>
                  ),
                },
              ]}
            />
          )}
        </DataTableCard>
      )}

      <Toast message={notice} onClose={() => setNotice('')} />

      <Modal
        open={editor !== false}
        title={editor ? 'Sửa đợt đóng góp' : 'Tạo đợt đóng góp mới'}
        onClose={() => !saving && setEditor(false)}
      >
        <form onSubmit={saveCampaign} className="ui-modal-form donation-campaign-editor" noValidate>
          <div className="donation-campaign-fields">
            <p className="donation-campaign-intro">
              Nhập thông tin và thời gian tiếp nhận đóng góp tự nguyện từ cư dân.
            </p>
            {formError && <p className="field-error" role="alert">{formError}</p>}
            {!editor && (
              <Input
                label="Mã đợt (tùy chọn)"
                placeholder="Để trống để hệ thống tự sinh mã DG..."
                maxLength={32}
                value={form.code}
                onChange={e => setForm({ ...form, code: e.target.value })}
              />
            )}
            <Input
              label="Tên đợt đóng góp"
              required
              maxLength={150}
              placeholder="Ví dụ: Ủng hộ đồng bào vùng lũ"
              value={form.name}
              onChange={e => setForm({ ...form, name: e.target.value })}
            />
            <div className="ui-field">
              <label htmlFor="campaign-purpose-input">
                Mục đích <span className="ui-required" aria-hidden="true">*</span>
              </label>
              <textarea
                id="campaign-purpose-input"
                className="ui-input"
                required
                maxLength={500}
                rows={4}
                placeholder="Mô tả mục đích và đối tượng được hỗ trợ…"
                aria-describedby="campaign-purpose-hint"
                value={form.purpose}
                onChange={e => setForm({ ...form, purpose: e.target.value })}
              />
              <p id="campaign-purpose-hint" className="ui-hint">Tối đa 500 ký tự.</p>
            </div>
            <div className="donation-campaign-dates">
              <Input
                label="Ngày bắt đầu"
                required
                type="date"
                max={form.endsOn || undefined}
                value={form.startsOn}
                onChange={e => setForm({ ...form, startsOn: e.target.value })}
              />
              <Input
                label="Ngày kết thúc"
                required
                type="date"
                min={form.startsOn || undefined}
                value={form.endsOn}
                onChange={e => setForm({ ...form, endsOn: e.target.value })}
              />
            </div>
          </div>
          <div className="ui-modal-actions">
            <Button type="button" variant="secondary" disabled={saving} onClick={() => setEditor(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? 'Đang lưu…' : editor ? 'Lưu thay đổi' : 'Tạo đợt đóng góp'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(donateTarget)}
        title="Ghi nhận đóng góp tiền mặt"
        onClose={() => !donating && setDonateTarget(null)}
      >
        <form onSubmit={submitDonation} className="ui-modal-form" noValidate>
          <p className="muted">
            {donateTarget?.name} · Đóng góp tự nguyện, không tạo công nợ hay hóa đơn.
          </p>
          {donateError && <p className="field-error" role="alert">{donateError}</p>}
          {householdsError && <div role="alert"><p className="field-error">{householdsError}</p><Button variant="secondary" onClick={() => setHouseholdsAttempt(n => n + 1)}>Tải lại danh sách hộ gia đình</Button></div>}
          {!householdsLoading && !householdsError && !households.length && <p className="ui-hint">Chưa có hộ gia đình đang cư trú để ghi nhận đóng góp.</p>}
          <Select
            label="Hộ gia đình đang cư trú"
            required
            disabled={householdsLoading || Boolean(householdsError) || !households.length || donating}
            value={donateForm.householdId}
            onChange={e => setDonateForm({ ...donateForm, householdId: e.target.value })}
          >
            <option value="">{householdsLoading ? 'Đang tải hộ gia đình…' : 'Chọn hộ gia đình'}</option>
            {households.map(h => (
              <option key={h.id} value={h.id}>
                {h.apartment.code} · {h.representative?.fullName || 'Chưa có chủ hộ'}
              </option>
            ))}
          </Select>
          <Input
            label="Số tiền đóng góp (VND)"
            required
            type="number"
            min="1"
            step="1"
            value={donateForm.amount}
            onChange={e => setDonateForm({ ...donateForm, amount: e.target.value })}
          />
          <Input
            label="Ghi chú"
            maxLength={500}
            value={donateForm.note}
            onChange={e => setDonateForm({ ...donateForm, note: e.target.value })}
          />
          <div className="ui-modal-actions">
            <Button type="button" variant="secondary" disabled={donating} onClick={() => setDonateTarget(null)}>
              Hủy
            </Button>
            <Button type="submit" disabled={donating || householdsLoading || Boolean(householdsError) || !households.length}>
              {donating ? 'Đang ghi nhận…' : 'Xác nhận đã nhận tiền mặt'}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(closeTarget)}
        title="Đóng đợt đóng góp"
        description={
          closeTarget
            ? `Sau khi đóng đợt "${closeTarget.name}", hệ thống sẽ ngừng tiếp nhận khoản đóng góp mới cho đợt này.`
            : ''
        }
        confirmLabel={closing ? 'Đang đóng…' : 'Xác nhận đóng đợt'}
        onClose={() => !closing && setCloseTarget(null)}
        onConfirm={() => void confirmClose()}
      />

      <Modal
        open={Boolean(createdReceipt)}
        title="Đã ghi nhận khoản đóng góp"
        onClose={() => setCreatedReceipt(null)}
      >
        {createdReceipt && (
          <div className="ui-modal-form">
            <p>
              Phiếu thu <strong>{createdReceipt.code}</strong> với số tiền{' '}
              <strong>{formatMoney(createdReceipt.amount)}</strong> đã được phát hành thành công.
            </p>
            <div className="ui-modal-actions">
              <Button variant="secondary" onClick={() => setCreatedReceipt(null)}>Đóng</Button>
              <Button
                onClick={() => {
                  const id = createdReceipt.id
                  setCreatedReceipt(null)
                  setDetailReceiptId(id)
                }}
              >
                <AppIcon name="print" />Xem & In chứng từ
              </Button>
            </div>
          </div>
        )}
      </Modal>


      {detailReceiptId && (
        <ReceiptDetailModal
          receiptId={detailReceiptId}
          onClose={() => setDetailReceiptId(null)}
        />
      )}
    </ListPageLayout>
  )
}

