import { useEffect, useState } from 'react'
import { api } from '../../lib/api'
import { useAuth } from '../auth/hooks/AuthProvider'
import { PageHeader } from '../../components/ui/PageHeader'
import { ListPageLayout, DataTableCard } from '../../components/ui/ListPageLayout'
import { Button } from '../../components/ui/Button'
import { Table } from '../../components/ui/Table'
import { Badge } from '../../components/ui/Badge'
import { Modal, ConfirmDialog } from '../../components/ui/Modal'
import { Toast } from '../../components/ui/Toast'
import { PageState } from '../../components/ui/PageState'
import { Pagination } from '../../components/ui/Pagination'
import { Input } from '../../components/ui/Input'
import './donation-campaigns.css'

type Campaign={id:number;code:string;name:string;purpose:string;startsOn:string;endsOn:string;status:'OPEN'|'CLOSED';revision:number}
type Page={items:Campaign[];totalPages:number;totalElements:number;page:number;size:number}
type Household={id:string;apartment:{code:string};representative:{fullName:string}|null}
type Stats={totalAmount:number;householdCount:number;receiptCount:number}
const localDate=()=>{const d=new Date();return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`}
export function DonationCampaignsPage(){
 const {user}=useAuth(), manage=user?.role==='ADMIN'||user?.role==='STAFF'
 const [data,setData]=useState<Page|null>(null),[households,setHouseholds]=useState<Household[]>([]),[loading,setLoading]=useState(true),[error,setError]=useState(''),[page,setPage]=useState(0),[attempt,setAttempt]=useState(0)
 const [editor,setEditor]=useState<Campaign|null|false>(false),[selected,setSelected]=useState<Campaign|null>(null),[receipt,setReceipt]=useState<{code:string;amount:number}|null>(null),[notice,setNotice]=useState('')
 const [stats,setStats]=useState<{campaign:Campaign;data:Stats}|null>(null)
 const [form,setForm]=useState({name:'',purpose:'',startsOn:localDate(),endsOn:localDate(),householdId:'',amount:'',note:''})
 useEffect(()=>{const c=new AbortController();setLoading(true);api<Page>(`/donation-campaigns?page=${page}&size=20&sort=startsOn,desc`,{signal:c.signal}).then(x=>setData(x)).catch(e=>{if(!c.signal.aborted)setError(e instanceof Error?e.message:'Không tải được đợt đóng góp.')}).finally(()=>{if(!c.signal.aborted)setLoading(false)});return()=>c.abort()},[page,attempt])
 useEffect(()=>{if(!manage)return;const c=new AbortController();api<{items:Household[]}>('/households?residing=true&page=0&size=100&sort=moveInDate,desc',{signal:c.signal}).then(x=>setHouseholds(x.items)).catch(()=>{});return()=>c.abort()},[manage])
 function open(c:Campaign|null){setEditor(c??null);setForm({name:c?.name||'',purpose:c?.purpose||'',startsOn:c?.startsOn||localDate(),endsOn:c?.endsOn||localDate(),householdId:'',amount:'',note:''})}
 async function save(e:React.FormEvent){e.preventDefault();try{const existing=editor&&typeof editor==='object'?editor:null;const csrf=await api<{headerName:string;token:string}>('/auth/csrf');await api(`/donation-campaigns${existing?`/${existing.id}`:''}`,{method:existing?'PUT':'POST',headers:{[csrf.headerName]:csrf.token},body:JSON.stringify({name:form.name,purpose:form.purpose,startsOn:form.startsOn,endsOn:form.endsOn})});setEditor(false);setNotice('Đã lưu đợt đóng góp.');setAttempt(x=>x+1)}catch(e){setNotice(e instanceof Error?e.message:'Không lưu được đợt đóng góp.')}}
 async function donate(e:React.FormEvent){e.preventDefault();if(!selected)return;try{const csrf=await api<{headerName:string;token:string}>('/auth/csrf');const r=await api<{receiptCode:string;amount:number}>(`/donation-campaigns/${selected.id}/donations`,{method:'POST',headers:{[csrf.headerName]:csrf.token},body:JSON.stringify({householdId:Number(form.householdId),amount:Number(form.amount),note:form.note||null})});setSelected(null);setReceipt({code:r.receiptCode,amount:r.amount});setAttempt(x=>x+1)}catch(e){setNotice(e instanceof Error?e.message:'Không ghi nhận được khoản đóng góp.')}}
 async function close(c:Campaign){try{const csrf=await api<{headerName:string;token:string}>('/auth/csrf');await api(`/donation-campaigns/${c.id}/close`,{method:'POST',headers:{[csrf.headerName]:csrf.token}});setNotice('Đã đóng đợt đóng góp.');setAttempt(x=>x+1)}catch(e){setNotice(e instanceof Error?e.message:'Không đóng được đợt đóng góp.')}}
 async function showStats(c:Campaign){try{setStats({campaign:c,data:await api<Stats>(`/donation-campaigns/${c.id}/statistics`)})}catch(e){setNotice(e instanceof Error?e.message:'Không tải được thống kê.') }}
 if(loading&&!data)return <PageState kind="loading" title="Đang tải đợt đóng góp…"/>;if(error&&!data)return <PageState kind="error" title={error} onRetry={()=>{setError('');setAttempt(x=>x+1)}}/>
 return <ListPageLayout><PageHeader title="Đóng góp tự nguyện" description="Theo dõi các đợt đóng góp và khoản tiền thực thu; đóng góp hoàn toàn tự nguyện." actions={manage?<Button onClick={()=>open(null)}>Tạo đợt</Button>:undefined}/><DataTableCard title="Các đợt đóng góp" count={data?.totalElements} countLabel="đợt"><Table caption="Các đợt đóng góp" columns={[{key:'code',title:'Mã',render:c=><strong>{c.code}</strong>},{key:'name',title:'Tên đợt',render:c=><><strong>{c.name}</strong><div className="muted">{c.purpose}</div></>},{key:'dates',title:'Thời gian',render:c=><>{c.startsOn} – {c.endsOn}</>},{key:'status',title:'Trạng thái',render:c=><Badge tone={c.status==='OPEN'?'success':'neutral'}>{c.status==='OPEN'?'Đang mở':'Đã đóng'}</Badge>},{key:'actions',title:'Thao tác',render:c=><div className="ui-row-actions">{manage&&<Button variant="secondary" onClick={()=>void showStats(c)}>Thực thu</Button>}{manage&&c.status==='OPEN'&&<><Button variant="secondary" onClick={()=>open(c)}>Sửa</Button><Button variant="secondary" onClick={()=>void close(c)}>Đóng đợt</Button><Button onClick={()=>{setSelected(c);setForm(f=>({...f,amount:'',note:''}))}}>Ghi nhận tiền mặt</Button></>}</div>}] } rows={data?.items||[]} rowKey={c=>c.id}/></DataTableCard>{data&&<Pagination page={page+1} pageSize={data.size} total={data.totalElements} onPageChange={p=>setPage(p-1)}/>}<Toast message={notice} onClose={()=>setNotice('')}/>
 <Modal open={editor!==false} title={editor?'Sửa đợt đóng góp':'Tạo đợt đóng góp'} onClose={()=>setEditor(false)}>
  <form onSubmit={save} className="ui-modal-form donation-campaign-editor">
   <div className="donation-campaign-fields">
    <p className="donation-campaign-intro">Nhập thông tin và thời gian tiếp nhận đóng góp tự nguyện từ cư dân.</p>
    <Input label="Tên đợt đóng góp" required maxLength={150} placeholder="Ví dụ: Ủng hộ đồng bào vùng lũ" value={form.name} onChange={e=>setForm({...form,name:e.target.value})}/>
    <div className="ui-field">
     <label htmlFor="campaign-purpose">Mục đích <span className="ui-required" aria-hidden="true">*</span></label>
     <textarea id="campaign-purpose" className="ui-input" required maxLength={500} rows={4} placeholder="Mô tả mục đích và đối tượng được hỗ trợ…" aria-describedby="campaign-purpose-hint" value={form.purpose} onChange={e=>setForm({...form,purpose:e.target.value})}/>
     <p id="campaign-purpose-hint" className="ui-hint">Tối đa 500 ký tự.</p>
    </div>
    <div className="donation-campaign-dates">
     <Input label="Ngày bắt đầu" required type="date" max={form.endsOn || undefined} value={form.startsOn} onChange={e=>setForm({...form,startsOn:e.target.value})}/>
     <Input label="Ngày kết thúc" required type="date" min={form.startsOn || undefined} value={form.endsOn} onChange={e=>setForm({...form,endsOn:e.target.value})}/>
    </div>
   </div>
   <div className="ui-modal-actions"><Button type="button" variant="secondary" onClick={()=>setEditor(false)}>Hủy</Button><Button type="submit">{editor?'Lưu thay đổi':'Tạo đợt đóng góp'}</Button></div>
  </form>
 </Modal>
 <Modal open={!!selected} title="Ghi nhận đóng góp tiền mặt" onClose={()=>setSelected(null)}><form onSubmit={donate} className="ui-modal-form"><p>{selected?.name} · Đóng góp tự nguyện, không tạo công nợ.</p><label>Hộ gia đình<select required value={form.householdId} onChange={e=>setForm({...form,householdId:e.target.value})}><option value="">Chọn hộ</option>{households.map(h=><option key={h.id} value={h.id}>{h.apartment.code} · {h.representative?.fullName||'Chưa có chủ hộ'}</option>)}</select></label><label>Số tiền (VND)<input required type="number" min="1" step="1" value={form.amount} onChange={e=>setForm({...form,amount:e.target.value})}/></label><label>Ghi chú<input maxLength={500} value={form.note} onChange={e=>setForm({...form,note:e.target.value})}/></label><div className="ui-modal-actions"><Button type="submit">Xác nhận đã nhận tiền mặt</Button></div></form></Modal>
 <ConfirmDialog open={!!receipt} title="Đã ghi nhận đóng góp" description={receipt?`Phiếu thu ${receipt.code} · ${receipt.amount.toLocaleString('vi-VN')} ₫`:''} confirmLabel="Đóng" onClose={()=>setReceipt(null)} onConfirm={()=>setReceipt(null)}/>
 <Modal open={!!stats} title={`Thực thu · ${stats?.campaign.name||''}`} onClose={()=>setStats(null)}><p>Tổng tiền: <strong>{stats?.data.totalAmount.toLocaleString('vi-VN')} ₫</strong></p><p>Số hộ đã đóng góp: {stats?.data.householdCount?.toLocaleString('vi-VN')}</p><p>Số giao dịch: {stats?.data.receiptCount?.toLocaleString('vi-VN')}</p><p className="muted">Thống kê tính từ phiếu DONATION đã ghi nhận.</p></Modal>
 </ListPageLayout>
}
