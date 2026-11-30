import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { api } from '../../lib/api'
import { useAuth } from '../auth/hooks/AuthProvider'
import { Button } from '../../components/ui/Button'
import { Input } from '../../components/ui/Input'
import { Modal } from '../../components/ui/Modal'

type Resident = { id: string; fullName: string; birthDate: string; gender: string; relationship: string; phone: string | null; identityNumber?: string | null; active: boolean; apartmentCode?: string; householdCode?: string }
type Household = { name: string; ownerName: string; id: string; code: string; apartmentCode: string; representativeId: string; representativeName: string; phone: string | null; memberCount: number; active: boolean; members?: Resident[] }
type Draft = { fullName: string; birthDate: string; gender: string; relationship: string; phone: string; identityNumber: string }
const empty: Draft = { fullName: '', birthDate: '', gender: 'OTHER', relationship: 'Thành viên', phone: '', identityNumber: '' }
export function HouseholdsPage({ residents = false }: { residents?: boolean }) {
 const { id } = useParams()
 const [filters, setFilters] = useSearchParams()
 const { user } = useAuth()
 const [items, setItems] = useState<(Household | Resident)[]>([])
 const [detail, setDetail] = useState<Household | null>(null)
 const [q, setQ] = useState('')
 const [search, setSearch] = useState('')
 const [page, setPage] = useState(0)
 const [total, setTotal] = useState(0)
 const [reload, setReload] = useState(0)
 const [error, setError] = useState('')
 const [loading, setLoading] = useState(true)
 const [editor, setEditor] = useState<{ member?: Resident } | null>(null)
 const [draft, setDraft] = useState<Draft>(empty)
 const [apartmentId, setApartmentId] = useState('')
 const [apartments, setApartments] = useState<{ id: string; code: string }[]>([])
 const [householdName, setHouseholdName] = useState('')
 const [ownerQuery, setOwnerQuery] = useState('')
 const [ownerId, setOwnerId] = useState('')
 const [owners, setOwners] = useState<{ id: string; fullName: string; username: string }[]>([])
 async function findOwners() {
  try { setOwners((await api<{ items: { id: string; fullName: string; username: string }[] }>('/apartments/owner-candidates?' + new URLSearchParams({ q: ownerQuery }))).items) }
  catch(e) { setError(e instanceof Error ? e.message : 'Không tìm được tài khoản') }
 }
 const [busy, setBusy] = useState(false)
 useEffect(() => {
  const controller = new AbortController(); setLoading(true); setError('')
  const params = new URLSearchParams(filters); params.set('q', q); params.set('page', String(page))
  const path = id ? '/households/' + id : (residents ? '/residents' : '/households') + '?' + params
  api<Household & { items: (Household | Resident)[]; totalElements: number }>(path, { signal: controller.signal })
   .then(data => { if (id) setDetail(data); else { setItems(data.items); setTotal(data.totalElements) } })
   .catch(e => { if (!controller.signal.aborted) setError(e.message) })
   .finally(() => { if (!controller.signal.aborted) setLoading(false) })
  return () => controller.abort()
 }, [id, residents, q, page, reload, filters])
 async function open(member?: Resident) {
  setDraft(member ? { ...member, phone: member.phone || '', identityNumber: member.identityNumber || '' } : empty)
  setError(''); setHouseholdName(''); setOwnerId(user?.role === 'OWNER' ? String(user.id) : ''); setOwners([]); setEditor({ member })
  if (!id) {
   try { setApartments((await api<{ items: { id: string; code: string }[] }>('/apartments?status=ACTIVE&size=100')).items) }
   catch (e) { setError(e instanceof Error ? e.message : 'Không tải được căn hộ') }
  }
 }
 async function write(path: string, method: string, body: unknown) {
  const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
  return api(path, { method, headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(body) })
 }
 async function save(event: React.FormEvent) {
  event.preventDefault(); if (busy) return; setBusy(true); setError('')
  const member = { ...draft, phone: draft.phone || null, identityNumber: draft.identityNumber || null }
  try {
   await write(id ? '/households/' + id + '/members' + (editor?.member ? '/' + editor.member.id : '') : '/households',
    editor?.member ? 'PUT' : 'POST', id ? member : { apartmentId, name: householdName, ownerUserId: user?.role === 'OWNER' ? user.id : Number(ownerId) })
   setEditor(null); setReload(value => value + 1)
  } catch (e) { setError(e instanceof Error ? e.message : 'Không lưu được') }
  finally { setBusy(false) }
 }
 async function changeRepresentative(member: Resident) {
  if (!window.confirm('Chọn ' + member.fullName + ' làm người đại diện?')) return
  setBusy(true)
  try { await write('/households/' + id + '/representative', 'PUT', { residentId: member.id }); setReload(v => v + 1) }
  catch (e) { setError(e instanceof Error ? e.message : 'Không lưu được') }
  finally { setBusy(false) }
 }
 return <>
  <section className="dashboard-intro"><h1>{id ? detail?.name || 'Chi tiết hộ' : residents ? 'Cư dân' : 'Hộ gia đình'}</h1>
   {!residents && (user?.role === 'ADMIN' || user?.role === 'OWNER') && <Button onClick={() => void open()}>{id ? 'Thêm thành viên' : 'Tạo hộ gia đình'}</Button>}
  </section>
  {error && <p role="alert" className="login-error">{error}</p>}
  {loading ? <p role="status">Đang tải…</p> : id && detail ? <section className="panel">
   <p>Căn hộ: {detail.apartmentCode} · Chủ hộ: {detail.ownerName} · {detail.memberCount} thành viên hiện tại</p>
   <table><thead><tr><th>Họ tên</th><th>Ngày sinh</th><th>Quan hệ</th><th>Liên hệ</th><th>Thao tác</th></tr></thead><tbody>
    {detail.members?.map(member => <tr key={member.id}><td>{member.fullName}{detail.representativeId === member.id ? ' (Đại diện)' : ''}</td><td>{member.birthDate}</td><td>{member.relationship}</td><td>{member.phone || '—'}</td>
     <td>{(user?.role === 'ADMIN' || user?.role === 'OWNER') && <><Button disabled={busy} onClick={() => void open(member)}>Sửa</Button>{detail.representativeId !== member.id && <Button disabled={busy} onClick={() => void changeRepresentative(member)}>Chọn đại diện</Button>}</>}</td></tr>)}
   </tbody></table></section> : <>
   <form onSubmit={event => { event.preventDefault(); setQ(search); setPage(0) }}><Input id="household-search" label="Tìm kiếm" value={search} maxLength={120} onChange={e => setSearch(e.target.value)} /><Button type="submit">Tìm kiếm</Button></form>
   <div className="apartment-form-row">
    <Input id="household-filter-apartment" label="Lọc theo ID căn hộ" type="number" min={1} value={filters.get('apartmentId') || ''} onChange={e => { setFilters(current => { const next = new URLSearchParams(current); if (e.target.value) next.set('apartmentId', e.target.value); else next.delete('apartmentId'); return next }); setPage(0) }} />
    {residents && <><Input id="resident-filter-household" label="Lọc theo ID hộ" type="number" min={1} value={filters.get('householdId') || ''} onChange={e => { setFilters(current => { const next = new URLSearchParams(current); if (e.target.value) next.set('householdId', e.target.value); else next.delete('householdId'); return next }); setPage(0) }} />
    <div className="ui-field"><label htmlFor="resident-filter-active">Trạng thái cư trú</label><select id="resident-filter-active" className="ui-input" value={filters.get('active') || ''} onChange={e => { setFilters(current => { const next = new URLSearchParams(current); if (e.target.value) next.set('active', e.target.value); else next.delete('active'); return next }); setPage(0) }}><option value="">Tất cả</option><option value="true">Đang cư trú</option><option value="false">Đã chuyển đi</option></select></div></>}
   </div>
   <section className="panel"><table><thead><tr><th>{residents ? 'Họ tên' : 'Tên hộ'}</th><th>Căn hộ</th><th>{residents ? 'Quan hệ' : 'Chủ hộ'}</th><th>{residents ? 'Trạng thái' : 'Thành viên'}</th></tr></thead><tbody>
    {items.map(row => residents ? <tr key={row.id}><td>{(row as Resident).fullName}</td><td>{row.apartmentCode}</td><td>{(row as Resident).relationship}</td><td>{row.active ? 'Đang cư trú' : 'Đã chuyển đi'}</td></tr> :
     <tr key={row.id}><td><Link to={'/households/' + row.id}>{(row as Household).name}</Link></td><td>{row.apartmentCode}</td><td>{(row as Household).ownerName}</td><td>{(row as Household).memberCount}</td></tr>)}
   </tbody></table>{!items.length && <p>Chưa có dữ liệu.</p>}
   <Button disabled={!page} onClick={() => setPage(v => v - 1)}>Trang trước</Button><span> Trang {page + 1} </span><Button disabled={(page + 1) * 20 >= total} onClick={() => setPage(v => v + 1)}>Trang sau</Button></section>
  </>}
  {editor && <Modal open title={id ? 'Thông tin thành viên' : 'Tạo hộ gia đình'} busy={busy} onClose={() => setEditor(null)}>
   <form onSubmit={event => void save(event)}>
    {!id && <>
     <Input id="household-name" label="Tên hộ gia đình" required maxLength={120} disabled={busy} value={householdName} onChange={e=>setHouseholdName(e.target.value)} />
     {user?.role === 'ADMIN' ? <><Input id="household-owner-search" label="Tìm tài khoản chủ hộ" maxLength={120} disabled={busy} value={ownerQuery} onChange={e=>setOwnerQuery(e.target.value)} />
     <Button disabled={busy} onClick={()=>void findOwners()}>Tìm kiếm</Button>
     <label htmlFor="household-owner">Chủ hộ</label><select id="household-owner" className="ui-input" required disabled={busy} value={ownerId} onChange={e=>setOwnerId(e.target.value)}><option value="">Chọn tài khoản đã có</option>{owners.map(o=><option key={o.id} value={o.id}>{o.fullName} ({o.username})</option>)}</select></> : <p className="ui-hint">Hộ gia đình sẽ được tạo cho tài khoản Chủ hộ đang đăng nhập.</p>}
    </>}
    {!id && <div className="ui-field"><label htmlFor="household-apartment">Căn hộ</label><select id="household-apartment" required className="ui-input" disabled={busy} value={apartmentId} onChange={e => setApartmentId(e.target.value)}><option value="">Chọn căn hộ</option>{apartments.map(a => <option key={a.id} value={a.id}>{a.code}</option>)}</select></div>}
    {id && <>{(['fullName', 'birthDate', 'relationship', 'phone', 'identityNumber'] as const).map((key, index) => <Input key={key} id={'resident-' + key} label={['Họ tên', 'Ngày sinh', 'Quan hệ với người đại diện', 'Số điện thoại', 'Số định danh'][index]} type={key === 'birthDate' ? 'date' : 'text'} required={index < 3} disabled={busy} value={draft[key]} onChange={e => setDraft(v => ({ ...v, [key]: e.target.value }))} />)}
    <label htmlFor="resident-gender">Giới tính</label><select id="resident-gender" className="ui-input" disabled={busy} value={draft.gender} onChange={e => setDraft(v => ({ ...v, gender: e.target.value }))}><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="OTHER">Khác</option></select></>}
    {error && <p role="alert">{error}</p>}<div className="ui-modal-actions"><Button disabled={busy} onClick={() => setEditor(null)}>Hủy</Button><Button type="submit" busy={busy}>Lưu</Button></div>
   </form>
  </Modal>}
 </>
}
