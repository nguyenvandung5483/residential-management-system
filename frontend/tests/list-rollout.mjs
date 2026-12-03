// Used by layout-browser.mjs; all API traffic stays inside its read-only fixture.
import { runIconChecks } from './icon-system.mjs'
export const rollout = { mode: 'ready', queries: [], writeMode: 'success', mutations: [], statuses: {}, createdUsers: [] }
const stamp = '2026-12-02T00:00:00Z'
const residents = Array.from({length:25},(_,i)=>({id:String(i+10),householdId:'11',apartmentId:'2',apartmentCode:'102',fullName:i?'Thành viên '+i:'Nguyễn Văn An',birthDate:'1985-05-01',gender:'MALE',relationship:i?'Con':'HEAD',representative:i===0,phone:'0901234567',identityNumber:'012345678901',active:i%3!==2,householdMoveInDate:'2026-01-01',createdAt:stamp,updatedAt:stamp}))
const users = Array.from({length:25},(_,i)=>({id:String(i+1),username:'account'+i,fullName:'Tài khoản '+i,role:i===0?'ADMIN':i===1?'STAFF':'RESIDENT',email:'account@example.test',phone:null,active:i%3!==2,residing:i===3,createdAt:stamp,updatedAt:stamp}))
const statuses=['PENDING','APPROVED','REJECTED','CANCELLED']
const requests = Array.from({length:25},(_,i)=>({id:String(i+1),residentId:'10',residentName:'Thành viên '+i,requestType:i%2?'ADD_RESIDENT':'UPDATE_RESIDENT',status:statuses[i%4],reason:'Cập nhật thông tin '+i,reviewNote:i%4===2?'Cần bổ sung thông tin':null,createdAt:stamp,data:{...residents[0],dateOfBirth:residents[0].birthDate,nationalId:residents[0].identityNumber}}))
export function listResponse(url,role) {
  const q=url.searchParams, current=Number(q.get('page'))||0, size=Number(q.get('size'))||20
  const source=url.pathname.includes('residence-requests')?requests:url.pathname.endsWith('users')?[...rollout.createdUsers,...users]:residents
  const items=(rollout.mode==='empty'?[]:source).map(row=>({...row,...(rollout.statuses[row.id]&&url.pathname.includes('residence-requests')?{status:rollout.statuses[row.id]}:{})})).filter(row=>{
    if(q.get('q')&&![row.fullName,row.username,row.phone,row.identityNumber,row.apartmentCode].join(' ').includes(q.get('q')))return false
    if(q.get('active')&&String(row.active)!==q.get('active'))return false
    if(q.get('status')&&(row.status|| (row.active?'ACTIVE':'INACTIVE'))!==q.get('status'))return false
    if(q.get('role')&&row.role!==q.get('role'))return false
    if(url.pathname.endsWith('users')&&role==='STAFF'&&row.role!=='RESIDENT')return false
    if(q.get('apartmentId')&&row.apartmentId!==q.get('apartmentId'))return false
    if(q.get('householdId')&&row.householdId!==q.get('householdId'))return false
    return true
  })
  if(q.get('sort')==='fullName,asc')items.sort((a,b)=>a.fullName.localeCompare(b.fullName,'vi'))
  if(q.get('sort')==='username,asc')items.sort((a,b)=>a.username.localeCompare(b.username,'vi'))
  if(url.pathname==='/api/residence-requests')return items.slice(current*20,(current+1)*20)
  return {items:items.slice(current*size,(current+1)*size),page:current,size,totalElements:items.length,totalPages:Math.ceil(items.length/size),...(url.pathname.endsWith('/mine')?{statistics:Object.fromEntries(statuses.map(status=>[status,requests.filter(r=>(rollout.statuses[r.id]||r.status)===status).length]))}:{})}
}

export async function runListGroup(group,h) {
  const {go,size,fill,clickText,check,evaluate,until,metrics,screenshot,modal,setRole}=h
  const path=group==='users'?'/users':group==='requests'?'/residence-requests':group==='mine'?'/my-requests':'/residents'
  setRole(group==='mine'?'RESIDENT':'ADMIN')
  await size(1440,900);await go(path)
  check(await evaluate('!!document.querySelector(".ui-list-page .ui-data-card .ui-table")'),'group uses shared list layout and table')
  if(group==='users'&&process.env.ICON_CHECKS==='1')await runIconChecks(h)
  if(group!=='requests')check(await evaluate('[...document.querySelectorAll(".ui-filter-bar .ui-input")].filter(n=>n.getClientRects().length).every(n=>Math.abs(n.getBoundingClientRect().height-40)<1)'),'toolbar controls share 40px height')
  check(await evaluate('[...document.querySelectorAll(".ui-row-actions button")].every(n=>n.getBoundingClientRect().height>=32&&n.getBoundingClientRect().height<=36)'),'row actions use compact shared height')
  if(group==='residents') {
    check(await evaluate('document.querySelector(".ui-list-count").textContent.includes("25")'),'resident total comes from all server pages')
    check(await evaluate('!document.querySelector(".ui-table").textContent.includes("012345678901")&&!document.querySelector(".ui-table").textContent.includes("8901")'),'resident list omits identity entirely')
    check(await evaluate('document.querySelectorAll(".ui-table th").length===8 && document.querySelectorAll(".resident-avatar").length===20'),'resident list has eight columns and letter avatars')
    check(await evaluate('JSON.stringify([...document.querySelectorAll(".ui-stat-card-value")].map(n=>n.textContent))===JSON.stringify(["25","17","8"])'),'resident statistics use global API totals')
    await fill('residents-page-size','10');await until('document.querySelectorAll(".ui-table tbody tr").length===10')
    await clickText('Sau');await until('new URLSearchParams(location.search).get("page")==="1"&&!document.querySelector(".ui-spinner")&&document.querySelector(".ui-pagination").textContent.includes("11–20")')
    for(let attempt=0;attempt<100&&!rollout.queries.some(r=>r.query.includes('page=1')&&r.query.includes('size=10'));attempt++)await new Promise(resolve=>setTimeout(resolve,20))
    check(rollout.queries.some(r=>r.query.includes('page=1')&&r.query.includes('size=10')),'resident pagination queries server')
    await fill('residents-search','Nguyễn Văn An');await clickText('Tìm kiếm');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&!document.querySelector(".ui-spinner")')
    check(await evaluate('new URLSearchParams(location.search).get("page")==="0"'),'resident search resets page')
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    for(const [id,value,key] of [['residents-apartment','2','apartmentId'],['residents-household','11','householdId'],['residents-active','true','active'],['residents-sort','birthDate,asc','sort']]) {
      if(id==='residents-household')await evaluate('document.querySelector(".residents-advanced").open=true')
      await fill(id,value);await until(`new URLSearchParams(location.search).get('${key}')===${JSON.stringify(value)}&&!document.querySelector('.ui-spinner')`)
      for(let attempt=0;attempt<100&&!rollout.queries.some(r=>new URLSearchParams(r.query).get(key)===value);attempt++)await new Promise(resolve=>setTimeout(resolve,20))
      check(rollout.queries.some(r=>new URLSearchParams(r.query).get(key)===value),'resident '+key+' preserved through API')
    }
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    await fill('residents-search','012345678901');await clickText('Tìm kiếm');await until('document.querySelector(".ui-list-count").textContent.includes("25")&&!document.querySelector(".ui-spinner")')
    check(rollout.queries.some(r=>r.query.includes('012345678901')),'resident CCCD search retained')
    await go(path)
    check(await evaluate('[...document.querySelectorAll(".ui-row-actions")].every(n=>n.querySelectorAll("a,button").length===2)&&!document.querySelector(".ui-table").textContent.includes("Lịch sử")'),'list retains only view and edit actions')
    await h.cmd('Emulation.setFocusEmulationEnabled',{enabled:true})
    await evaluate('document.activeElement.blur();document.querySelector(".ui-row-actions a").focus()')
    await until('document.querySelector("[role=tooltip]")?.textContent==="Xem chi tiết"')
    check(await evaluate('document.querySelectorAll("[role=tooltip]").length===1&&![...document.querySelectorAll(".ui-row-actions a,.ui-row-actions button")].some(n=>n.hasAttribute("title"))'),'row actions use one shared tooltip without native titles')
    await evaluate('document.querySelector(".ui-row-actions a").click()');await until('location.pathname.startsWith("/residents/")&&!!document.querySelector(".resident-info-grid")')
    check(await evaluate('location.pathname==="/residents/10"'),'Eye navigates to resident detail')
    await go(path)
    await clickText('Thêm nhân khẩu');await until('document.getElementById("resident-fullName")');await modal('resident create')
    await evaluate('document.querySelector(".ui-row-actions button").click()');await until('document.getElementById("resident-fullName")')
    check(await evaluate('document.getElementById("resident-fullName").value==="Nguyễn Văn An"&&document.getElementById("resident-identityNumber").value==="012345678901"'),'edit keeps full identity in authorized form')
    await modal('resident edit')
    await go('/residents/10?active=true&page=1')
    check(await evaluate('document.querySelector("[role=tabpanel]:not([hidden])").textContent.includes("012345678901")'),'authorized detail displays full identity')
    check(await evaluate('[...document.querySelectorAll("a")].some(n=>n.getAttribute("href")==="/households/11")&&document.querySelector(".apartment-back-link").getAttribute("href").includes("active=true&page=1")'),'detail links to household and preserves list filters')
    await clickText('Rời hộ gia đình');await until('document.querySelector("dialog[open]")')
    check(await evaluate('document.querySelector("dialog[open]").textContent.includes("Cần đổi chủ hộ")&&!document.getElementById("resident-moveout-date")'),'HEAD click explains block without opening mutation form')
    await clickText('Đã hiểu')
    await clickText('Đăng ký cư trú')
    check(await evaluate('document.querySelector("[role=tabpanel]:not([hidden])").textContent.includes("Chưa hỗ trợ đăng ký cư trú")&&!document.querySelector("[role=tabpanel]:not([hidden]) input")'),'unfinished registration offers no unsupported writes')
    await clickText('Lịch sử biến động');await until('document.querySelector("[role=tabpanel]:not([hidden]) .ui-table")')
    check(await evaluate('document.querySelector("[role=tabpanel]:not([hidden])").textContent.includes("Tiếp nhận hộ")'),'history reuses existing events endpoint')
    await screenshot('resident-detail-history')
    await clickText('Thông tin cá nhân');await screenshot('resident-detail-personal')
    await go('/residents/11');await clickText('Rời hộ gia đình');await until('document.getElementById("resident-moveout-date")');await modal('non-head resident move-out')
    await go('/residents/12');await clickText('Chỉnh sửa');await until('document.querySelector("dialog[open]")')
    check(await evaluate('document.querySelector("dialog[open]").textContent.includes("đã ngừng cư trú")&&!document.getElementById("resident-fullName")'),'inactive edit explains business block')
    await clickText('Đã hiểu')
    await go('/residents/999');check(await evaluate('document.body.textContent.includes("Không tìm thấy nhân khẩu")'),'missing resident shows empty state')
    await go(path);await evaluate('document.querySelectorAll(".ui-stat-card-trigger")[2].click()');await until('new URLSearchParams(location.search).get("active")==="false"&&!document.querySelector(".ui-spinner")&&document.querySelector(".ui-list-count")?.textContent.includes("8")')
    check(await evaluate('document.querySelector(".ui-list-count").textContent.includes("8")'),'StatCard applies active filter')
    setRole('STAFF');await go(path);check(await evaluate('!![...document.querySelectorAll("button")].find(n=>n.textContent.includes("Thêm nhân khẩu"))'),'STAFF retains resident management')
    await go('/residents/10');check(await evaluate('document.querySelector("[role=tabpanel]:not([hidden])").textContent.includes("012345678901")'),'STAFF retains authorized detail')
    setRole('RESIDENT');await go('/residents/10');check(await evaluate('!document.querySelector(".resident-info-grid")'),'RESIDENT cannot access management details')
    setRole('ADMIN');await go(path)
  }
  if(group==='users') {
    check(await evaluate('document.querySelector(".ui-list-count").textContent.includes("25")'),'account count comes from server total')
    check(await evaluate('["Quản trị viên","Nhân viên","Cư dân"].every(label=>document.querySelector(".ui-table tbody").textContent.includes(label))'),'account roles are translated and all three remain listed for ADMIN')
    check(await evaluate('[...document.querySelectorAll(".ui-table tbody tr")].filter(n=>n.textContent.includes("Cư dân")).every(n=>!n.textContent.includes("Đổi vai trò"))'),'resident accounts never offer role changes')
    check(await evaluate('(() => {const row=[...document.querySelectorAll(".ui-table tbody tr")].find(n=>n.textContent.includes("account3"));return [...row.querySelectorAll("button")].find(n=>n.textContent==="Khóa").disabled})()'),'active household head cannot be locked from list')
    await fill('users-page-size','10');await until('document.querySelectorAll(".ui-table tbody tr").length===10')
    await clickText('Sau');await until('document.querySelector(".ui-pagination").textContent.includes("11–20")')
    check(rollout.queries.some(r=>r.path==='/api/users'&&r.query.includes('page=1')),'account pagination queries next page')
    await fill('users-search','account24');await clickText('Tìm kiếm');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("account24")&&document.querySelector(".ui-pagination").textContent.includes("1–1")'),'account search resets page and returns match')
    await clickText('Xóa bộ lọc');await until('document.querySelector(".ui-list-count").textContent.includes("25")&&!document.querySelector(".ui-spinner")')
    await fill('users-role','RESIDENT');await until('document.querySelector(".ui-list-count").textContent.includes("23")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('[...document.querySelectorAll(".ui-table tbody tr")].every(n=>n.textContent.includes("Cư dân"))'),'role filter shows residents')
    await fill('users-status','INACTIVE');await until('document.querySelector(".ui-list-count").textContent.includes("8")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('[...document.querySelectorAll(".ui-table tbody tr")].every(n=>n.textContent.includes("Đã khóa"))'),'status filter shows locked accounts')
    await fill('users-sort','username,asc');await until('!document.querySelector(".ui-spinner")')
    check(rollout.queries.some(r=>r.query.includes('username%2Casc')),'account sorting reaches API')
    await clickText('Xóa bộ lọc');await until('document.querySelector(".ui-list-count").textContent.includes("25")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.getElementById("users-search").value===""&&document.getElementById("users-role").textContent.includes("Tất cả")&&document.getElementById("users-sort").textContent.includes("Mới nhất")'),'clear restores account filters')
    await clickText('Cấp tài khoản');await until('document.getElementById("managed-username")')
    await evaluate('document.getElementById("managed-role").click()');await until('document.querySelector(".ui-dropdown-menu")')
    check(await evaluate('JSON.stringify([...document.querySelectorAll(".ui-dropdown-option")].map(n=>n.dataset.value))===JSON.stringify(["ADMIN","STAFF"])'),'direct creation only offers management roles')
    await evaluate('document.querySelector(".ui-dropdown-option[data-value=ADMIN]").click()')
    check(await evaluate('document.querySelector("dialog").textContent.includes("Tài khoản cư dân được tạo tự động khi tiếp nhận hộ gia đình.")'),'creation explains resident intake policy')
    await screenshot('account-policy-create-1440');await modal('account create')
    await evaluate('document.querySelector(".ui-row-actions button").click()');await until('document.getElementById("managed-username")')
    check(await evaluate('document.getElementById("managed-username").value==="account0"'),'account edit preloads selected account');await modal('account edit')
    await clickText('Đổi vai trò');await until('document.getElementById("user-new-role")');await modal('account role confirmation')
    await clickText('Khóa');await until('document.querySelector("dialog[open]")');await modal('account lock confirmation')
    await clickText('Mở khóa');await until('document.querySelector("dialog[open]")');await modal('account unlock confirmation')
    setRole('STAFF');await go(path)
    check(await evaluate('document.getElementById("users-role").disabled&&![...document.querySelectorAll(".ui-row-actions button")].some(n=>n.textContent.includes("Đổi vai trò"))'),'STAFF cannot change account roles')
    check(await evaluate('![...document.querySelectorAll("button")].some(n=>n.textContent.includes("Cấp tài khoản"))'),'STAFF has no direct creation action')
    setRole('ADMIN')
    await go(path);await clickText('Cấp tài khoản');await until('document.getElementById("managed-username")')
    await evaluate('document.getElementById("managed-user-form").requestSubmit()')
    check(rollout.mutations.length===0,'invalid direct creation never submits')
    await fill('managed-username','policy_admin');await fill('managed-fullName','Quản trị kiểm thử');await fill('managed-password','Policy-Test-2026');await fill('managed-role','ADMIN')
    await evaluate('document.getElementById("managed-user-form").requestSubmit()');await until('!document.querySelector("dialog[open]")&&!document.querySelector(".ui-spinner")')
    check(rollout.mutations.at(-1).method==='POST'&&rollout.mutations.at(-1).payload.role==='ADMIN'&&rollout.mutations.at(-1).payload.username==='policy_admin','direct creation sends selected management role and original payload')
    check(Object.keys(rollout.mutations.at(-1).headers).some(key=>key.toLowerCase()==='x-csrf-token'),'account creation sends CSRF token')
    await until('document.querySelector(".ui-list-count")?.textContent.includes("26")')
    check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("policy_admin")'),'successful direct creation refreshes management list')
  }
  if(group==='requests') {
    check(await evaluate('!document.querySelector(".ui-list-count")&&!document.querySelector(".ui-stat-card")&&!document.querySelector(".ui-table").textContent.includes("012345678901")'),'review list does not invent totals or expose identities')
    check(await evaluate('document.querySelector(".ui-pagination").textContent.includes("1–20 bản ghi")&&!document.querySelector(".ui-pagination").textContent.includes(" / ")'),'review pagination shows range without invented total')
    await clickText('Sau');await until('document.querySelectorAll(".ui-table tbody tr").length===5&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-pagination").textContent.includes("21–25")&&[...document.querySelectorAll(".ui-pagination button")].at(-1).disabled'),'review last page disables next')
    await clickText('Trước');await until('document.querySelectorAll(".ui-table tbody tr").length===20&&!document.querySelector(".ui-spinner")')
    await evaluate('document.querySelector(".ui-row-actions button").focus();document.querySelector(".ui-row-actions button").click()');await until('document.getElementById("review-note-1")')
    check(await evaluate('document.querySelector("dialog").textContent.includes("012345678901")&&[...document.querySelectorAll("dialog button")].find(n=>n.textContent==="Từ chối").disabled'),'pending review opens full details and requires rejection reason')
    await fill('review-note-1','Cần bổ sung giấy tờ')
    rollout.writeMode='failure';await clickText('Từ chối');await until('document.querySelector("dialog [role=alert]")')
    check(await evaluate('document.getElementById("review-note-1").value==="Cần bổ sung giấy tờ"&&!!document.querySelector("dialog[open]")'),'review error preserves reason and open modal')
    check(rollout.mutations.at(-1).method==='PUT'&&rollout.mutations.at(-1).payload.approved===false&&rollout.mutations.at(-1).payload.note==='Cần bổ sung giấy tờ','review rejection preserves endpoint and payload')
    rollout.writeMode='success';await clickText('Từ chối');await until('!document.querySelector("dialog[open]")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-table tbody tr").textContent.includes("Từ chối")'),'review success reloads status')
    await evaluate('[...document.querySelectorAll(".ui-row-actions button")][4].click()');await until('document.getElementById("review-note-5")');await clickText('Duyệt');await until('!document.querySelector("dialog[open]")&&!document.querySelector(".ui-spinner")')
    check(rollout.mutations.at(-1).payload.approved===true&&rollout.mutations.at(-1).payload.note===null,'approval preserves optional note')
    await evaluate('document.querySelector(".ui-row-actions button").click()');await until('document.querySelector("dialog[open]")')
    check(await evaluate('![...document.querySelectorAll("dialog button")].some(n=>["Duyệt","Từ chối"].includes(n.textContent))'),'processed review exposes no decision actions');await modal('review details')
    setRole('STAFF');await go(path);await evaluate('[...document.querySelectorAll(".ui-row-actions button")][8].click()');await until('document.getElementById("review-note-9")');await modal('STAFF pending review');setRole('ADMIN')
  }
  if(group==='mine') {
    check(await evaluate('JSON.stringify([...document.querySelectorAll(".ui-stat-card-value")].map(n=>n.textContent))===JSON.stringify(["25","7","6","6","6"])'),'own request stats use all server statuses across pages')
    await clickText('Sau');await until('document.querySelectorAll(".ui-table tbody tr").length===5&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-pagination").textContent.includes("21–25 / 25")'),'own request next page uses server total')
    await fill('own-requests-status','REJECTED');await until('document.querySelectorAll(".ui-table tbody tr").length===6&&!document.querySelector(".ui-spinner")')
    check(await evaluate('!new URLSearchParams(location.search).has("page")&&[...document.querySelectorAll(".ui-table tbody tr")].every(n=>n.textContent.includes("Từ chối")&&!n.textContent.includes("Hủy yêu cầu"))'),'status filter resets page and completed requests cannot be cancelled')
    await clickText('Chi tiết');await until('document.querySelector("dialog[open]")')
    check(await evaluate('document.querySelector("dialog").textContent.includes("Cần bổ sung thông tin")&&document.querySelector("dialog").textContent.includes("012345678901")'),'own details retain rejection reason and authorized identity');await modal('own request details')
    await fill('own-requests-status','PENDING');await until('document.querySelectorAll(".ui-table tbody tr").length===7&&!document.querySelector(".ui-spinner")')
    await clickText('Hủy yêu cầu');await until('document.querySelector("dialog[open]")')
    rollout.writeMode='failure'
    await evaluate('[...document.querySelectorAll("dialog button")].find(n=>n.textContent==="Hủy yêu cầu").click()');await until('document.querySelector("dialog [role=alert]")')
    check(await evaluate('!!document.querySelector("dialog[open]")'),'cancel failure keeps confirmation open')
    rollout.writeMode='success'
    await evaluate('[...document.querySelectorAll("dialog button")].find(n=>n.textContent==="Hủy yêu cầu").click()');await until('!document.querySelector("dialog[open]")&&!document.querySelector(".ui-spinner")')
    check(rollout.mutations.at(-1).method==='PUT'&&rollout.mutations.at(-1).path==='/api/residence-requests/1/cancel'&&JSON.stringify(rollout.mutations.at(-1).payload)==='{}','cancel preserves endpoint and empty payload')
    await until('document.querySelectorAll(".ui-table tbody tr").length===6')
    check(await evaluate('document.querySelector(".ui-stat-card-value").textContent==="25"'),'cancellation preserves overall request count')
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-list-count").textContent.includes("25")'),'clear status restores all own requests')
  }
  for(const mode of ['empty','error','loading']) {
    rollout.mode=mode
    if(mode==='loading') {
      await h.cmd('Page.navigate',{url:h.base+path});await until('document.querySelector(".ui-spinner")')
      check(await evaluate('!document.querySelector(".ui-pagination")'),'loading hides stale pagination')
      await until('!document.querySelector(".ui-spinner")')
    } else {
      await go(path)
      check(await evaluate(`!!document.querySelector('.ui-page-state--${mode}')&&!document.querySelector('.ui-pagination')`),mode+' uses shared state and hides pagination')
      if(mode==='error') {rollout.mode='ready';await clickText('Thử lại');await until('document.querySelectorAll(".ui-table tbody tr").length===20');check(true,'retry restores records')}
    }
  }
  rollout.mode='ready'
  for(const [w,height] of [[1920,1080],[1440,900],[1366,768],[768,1024],[390,844]]) {
    await size(w,height);await go(path);await metrics(group+' '+w+'x'+height)
    await evaluate('document.querySelector(".app-scroll").scrollTop=0')
    check(await evaluate('document.querySelector("h1").getBoundingClientRect().top>=document.querySelector(".app-header").getBoundingClientRect().bottom'),'title clears header '+w)
    if(w===1440)check(await evaluate('document.querySelector(".ui-table tbody tr").getBoundingClientRect().bottom<innerHeight'),'first row visible at 1440x900')
    await screenshot(group+'-list-modern-'+w)
    if(group==='residents') {
      await go('/residents/10');await metrics('resident detail '+w+'x'+height)
      await evaluate('document.querySelector(".app-scroll").scrollTop=0')
      await screenshot('resident-detail-modern-'+w)
      await h.cmd('Emulation.setFocusEmulationEnabled',{enabled:true})
      await evaluate('document.querySelector("[role=tab]").focus()')
      await h.cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'End',code:'End'})
      await until('document.querySelectorAll("[role=tab]")[2].getAttribute("aria-selected")==="true"')
      check(await evaluate('document.activeElement===document.querySelectorAll("[role=tab]")[2]'),'detail tabs support keyboard End '+w)
    }
  }
  if(group!=='mine') {
    setRole('RESIDENT');await go(path)
    check(await evaluate(group==='requests'?'location.pathname==="/my-requests"':'!document.querySelector(".ui-list-page")&&document.body.textContent.includes("Không có quyền")'),'resident ownership route is preserved')
  } else {
    setRole('ADMIN');await go(path)
    check(await evaluate('!document.querySelector(".ui-list-page")&&document.body.textContent.includes("Không có quyền")'),'management cannot access resident-only request route')
  }
}
