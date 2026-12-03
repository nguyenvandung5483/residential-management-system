// Run against a Vite server and a dedicated headless Chrome with --remote-debugging-port=9334.
// API traffic is fulfilled locally: these checks never write application data.
import fs from 'node:fs/promises'
import { listResponse, runListGroup, rollout } from './list-rollout.mjs'
await fs.mkdir('.local', { recursive: true })
const base = process.env.BLUEMOON_UI_URL || 'http://127.0.0.1:5173'
const debugUrl = process.env.BLUEMOON_BROWSER_DEBUG_URL || 'http://127.0.0.1:9334'
const tabs = await (await fetch(debugUrl + '/json')).json()
const ws = new WebSocket(tabs.find(tab => tab.type === 'page').webSocketDebuggerUrl)
await new Promise(resolve => ws.addEventListener('open', resolve, { once: true }))
let seq = 0, role = 'ADMIN', guest = false
let statisticsMode = 'ready'
const statisticsReads = []
let apartmentMode = 'legacy'
const apartmentQueries = []
let detailMode = 'ready', historyMode = 'ready'
const privateApartmentReads = []
let apartmentFormMode = 'blocked'
let releaseApartmentSave
const apartmentSubmissions = []
let householdsMode = 'legacy'
const householdQueries = []
const pending = new Map(), results = [], errors = [], writes = []
function cmd(method, params = {}) { const id = ++seq; return new Promise((resolve, reject) => { pending.set(id, { resolve, reject }); ws.send(JSON.stringify({ id, method, params })) }) }
const stamp = '2026-12-02T00:00:00Z'
const owner = { id: '10', householdId: '11', apartmentId: '2', apartmentCode: '102', fullName: 'Nguyễn Văn An', birthDate: '1985-05-01', gender: 'MALE', relationship: 'HEAD', representative: true, phone: '0901234567', identityNumber: '012345678901', active: true, householdMoveInDate: '2026-01-01', createdAt: stamp, updatedAt: stamp }
const members = Array.from({ length: 20 }, (_, i) => ({ ...owner, id: String(10 + i), fullName: i ? 'Thành viên ' + i : owner.fullName, relationship: i ? 'Con' : 'HEAD', representative: i === 0 }))
const household = { id: '11', active: true, moveInDate: '2026-01-01', moveOutDate: null, memberCount: members.length, apartment: { id: '2', code: '102', floor: 1, area: '100' }, account: { id: '2', username: 'head102', fullName: owner.fullName, email: 'head@example.test', active: true }, representative: owner, members, note: null, createdAt: stamp, updatedAt: stamp }
const apartments = Array.from({ length: 20 }, (_, i) => ({ id: String(i + 1), code: String(101 + i), floor: 1, area: '100', occupied: i > 0, occupancyStatus: i ? 'OCCUPIED' : 'VACANT', household: i ? household : null }))
const users = Array.from({ length: 20 }, (_, i) => ({ id: String(i + 1), username: 'account' + i, fullName: 'Tài khoản ' + i, role: 'RESIDENT', email: 'account@example.test', phone: null, active: true, createdAt: stamp, updatedAt: stamp }))
const events = Array.from({ length: 10 }, (_, i) => ({ id: String(i), residentId: '10', residentName: owner.fullName, householdId: '11', apartmentId: '2', apartmentCode: '102', eventType: 'MOVE_IN', effectiveDate: '2026-01-01', reason: 'Tiếp nhận hộ', beforeSnapshot: null, afterSnapshot: JSON.stringify({ fullName: owner.fullName, householdId: '11' }), recordedById: '1', recordedByName: 'Admin', recordedAt: stamp }))
const requests = Array.from({ length: 12 }, (_, i) => ({ id: String(i + 1), residentId: '10', residentName: owner.fullName, requestType: 'UPDATE_RESIDENT', status: 'PENDING', reason: 'Cập nhật thông tin', reviewNote: null, createdAt: stamp, data: { ...owner, dateOfBirth: owner.birthDate, nationalId: owner.identityNumber } }))
const page = items => ({ items, page: 0, size: 20, totalElements: items.length, totalPages: 1 })
ws.addEventListener('message', async event => {
  const msg = JSON.parse(event.data)
  if (msg.id) { const item = pending.get(msg.id); pending.delete(msg.id); msg.error ? item?.reject(msg.error) : item?.resolve(msg.result); return }
  if (msg.method === 'Runtime.exceptionThrown') { errors.push(JSON.stringify(msg.params.exceptionDetails)); return }
  if (msg.method !== 'Fetch.requestPaused') return
  const { requestId, request } = msg.params
  try {
    const url = new URL(request.url)
    let data, status = 200
    if (url.pathname === '/api/auth/me') { data = guest ? { code: 'UNAUTHENTICATED' } : { id: 1, username: 'layout-test', fullName: 'Kiểm tra ' + role, role }; if (guest) status = 401 }
    else if (url.pathname === '/api/auth/csrf') data = { headerName: 'X-CSRF-TOKEN', token: 'fixture' }
    else if (request.method !== 'GET') {
      writes.push(url.pathname)
      if (process.env.LIST_GROUP === 'users' && request.method === 'POST' && url.pathname === '/api/users') {
        const payload=JSON.parse(request.postData)
        rollout.mutations.push({path:url.pathname,method:request.method,payload,headers:request.headers})
        if(role!=='ADMIN'){status=403;data={message:'Chỉ Quản trị viên được cấp tài khoản'}}
        else if(!['ADMIN','STAFF'].includes(payload.role)){status=400;data={message:'Vai trò không hợp lệ',fieldErrors:{role:'Chỉ chọn Quản trị viên hoặc Nhân viên'}}}
        else {data={id:'99',...payload,email:null,phone:null,active:true,residing:false,createdAt:stamp,updatedAt:stamp};delete data.password;rollout.createdUsers.push(data)}
      }
      else if (process.env.LIST_GROUP && /^\/api\/residence-requests\/\d+\/(?:review|cancel)$/.test(url.pathname)) {
        const payload=JSON.parse(request.postData)
        rollout.mutations.push({path:url.pathname,method:request.method,payload,headers:request.headers})
        if(rollout.writeMode==='failure'){status=500;data={message:'Chưa lưu được yêu cầu kiểm thử'}}
        else {
          const id=url.pathname.split('/')[3]
          rollout.statuses[id]=url.pathname.endsWith('/cancel')?'CANCELLED':payload.approved?'APPROVED':'REJECTED'
          data={}
        }
      }
      else if (apartmentFormMode !== 'blocked' && /^\/api\/apartments(?:\/\d+)?$/.test(url.pathname)) {
        const payload = JSON.parse(request.postData)
        apartmentSubmissions.push({method:request.method,path:url.pathname,payload,headers:request.headers})
        if (apartmentFormMode === 'pending') await new Promise(resolve => { releaseApartmentSave=resolve })
        if (apartmentFormMode === 'field-error') { status=409;data={message:'Mã căn hộ đã tồn tại.',fieldErrors:{code:'Mã căn hộ đã được sử dụng.'}} }
        else if (apartmentFormMode === 'failure') { status=500;data={message:'Chưa lưu được căn hộ. Vui lòng thử lại.'} }
        else data={...apartments[0],id:url.pathname.split('/')[3]||'99',...payload}
      }
      else if (url.pathname === '/api/household-intake/validate') { data = null; status = 204 }
      else { data = { message: 'Unexpected mutation blocked by layout fixture' }; status = 400 }
    }
    else if (url.pathname === '/api/health') data = { status: 'UP', application: 'BlueMoon API', database: 'MySQL' }
    else if (url.pathname === '/api/users/me') data = { ...users[0], role }
    else if (process.env.LIST_GROUP && ['/api/residents','/api/users','/api/residence-requests','/api/residence-requests/mine'].includes(url.pathname)) {
      rollout.queries.push({path:url.pathname,query:url.search,role})
      if (rollout.mode === 'loading') await new Promise(resolve=>setTimeout(resolve,800))
      if (rollout.mode === 'error') {status=500;data={message:'Lỗi danh sách kiểm thử'}}
      else data=listResponse(url,role)
    }
    else if (process.env.LIST_GROUP === 'residents' && /^\/api\/residents\/\d+$/.test(url.pathname)) {
      data = listResponse(new URL(base + '/api/residents?size=100'),role).items.find(row=>row.id===url.pathname.split('/')[3])
      if (!data) { status=404;data={message:'Không tìm thấy nhân khẩu'} }
    }
    else if (url.pathname === '/api/users') data = page(users)
    else if (url.pathname === '/api/apartments/statistics') {
      statisticsReads.push(role)
      if (statisticsMode === 'loading') await new Promise(resolve => setTimeout(resolve, 800))
      if (statisticsMode === 'error') { status = 500; data = { message: 'Lỗi thống kê minh họa' } }
      else data = statisticsMode === 'empty' ? { total: 0, occupied: 0, vacant: 0 } : { total: 20, occupied: 19, vacant: 1 }
    }
    else if (url.pathname === '/api/apartments') {
      apartmentQueries.push(url.search)
      if (apartmentMode === 'loading') await new Promise(resolve => setTimeout(resolve, 800))
      if (apartmentMode === 'error') { status = 500; data = { message: 'Lỗi danh sách minh họa' } }
      else if (apartmentMode === 'legacy') data = page(apartments)
      else {
        const query = url.searchParams
        const items = (role === 'RESIDENT' ? apartments.slice(1,2) : apartments).filter(a =>
          a.code.includes(query.get('q') || '') && (!query.get('floor') || a.floor === Number(query.get('floor'))) &&
          (!query.get('occupancy') || a.occupancyStatus === query.get('occupancy')))
        const size = Number(query.get('size')) || 20, current = Number(query.get('page')) || 0
        data = { items: items.slice(current*size,(current+1)*size), page: current, size, totalElements: items.length, totalPages: Math.ceil(items.length/size) }
      }
    }
    else if (/^\/api\/apartments\/\d+$/.test(url.pathname)) {
      if (detailMode === 'loading') await new Promise(resolve => setTimeout(resolve, 800))
      if (detailMode === 'forbidden') { status = 403; data = { message: 'Forbidden' } }
      else data = apartments.find(a => a.id === url.pathname.split('/').at(-1))
    }
    else if (url.pathname.endsWith('/residence-history')) {
      privateApartmentReads.push({role, path:url.pathname})
      if (historyMode === 'error') { status=500; data={message:'Lỗi lịch sử minh họa'} }
      else data = historyMode === 'empty' ? [] : [{ ...household, id: '11', headName: owner.fullName, current: true }]
    }
    else if (url.pathname === '/api/households') {
      householdQueries.push(url.search)
      if (householdsMode === 'loading') await new Promise(resolve=>setTimeout(resolve,800))
      if (householdsMode === 'error') { status=500;data={message:'Lỗi danh sách hộ minh họa'} }
      else if (householdsMode === 'legacy') data = page(Array.from({ length: 20 }, (_, i) => ({ ...household, id: String(i + 11) })))
      else {
        const query=url.searchParams, current=Number(query.get('page'))||0, size=Number(query.get('size'))||20
        const items=Array.from({length:25},(_,i)=>({...household,id:String(i+11),active:i%3!==0,moveOutDate:i%3===0?'2026-11-01':null,
          apartment:{...household.apartment,id:String(i+2),code:String(i+102)},representative:{...owner,fullName:`Nguyễn Văn ${i+1}`}}))
          .filter(item=>(!query.get('active')||String(item.active)===query.get('active'))&&
            [item.apartment.code,item.representative.fullName,item.representative.phone,item.representative.identityNumber].join(' ').includes(query.get('q')||''))
        data={items:items.slice(current*size,(current+1)*size),page:current,size,totalElements:items.length,totalPages:Math.ceil(items.length/size)}
      }
    }
    else if (url.pathname === '/api/households/me' || /^\/api\/households\/\d+$/.test(url.pathname)) data = household
    else if (url.pathname === '/api/household-intake/apartment-candidates') data = page([apartments[0]])
    else if (url.pathname.endsWith('/events')) { privateApartmentReads.push({role,path:url.pathname}); data = events }
    else if (url.pathname === '/api/residents') data = page(members)
    else if (url.pathname === '/api/residence-requests/mine') data = { ...page(requests), statistics: { PENDING: 12, APPROVED: 0, REJECTED: 0, CANCELLED: 0 } }
    else if (url.pathname === '/api/residence-requests') data = requests
    else if (url.pathname === '/api/household-contacts') data = members
    else data = {}
    await cmd('Fetch.fulfillRequest', { requestId, responseCode: status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: status === 204 ? '' : Buffer.from(JSON.stringify(data)).toString('base64') })
  } catch (error) { if (!/InterceptionId|Invalid interception|Invalid parameters/.test(JSON.stringify(error))) errors.push(JSON.stringify(error)); try { await cmd('Fetch.failRequest', { requestId, errorReason: 'Failed' }) } catch {} }
})
await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Fetch.enable', { patterns: [{ urlPattern: base + '/api/*' }] })
const evaluate = async expression => { const value = await cmd('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true }); if (value.exceptionDetails) throw new Error(JSON.stringify(value.exceptionDetails)); return value.result.value }
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
async function until(expression) { for (let i = 0; i < 100; i++) { if (await evaluate('Boolean(' + expression + ')')) return; await delay(50) } throw new Error('Timeout: ' + expression) }
function check(condition, message, details) { if (!condition) throw new Error(message + (details ? ': ' + JSON.stringify(details) : '')); results.push(message) }
async function go(path) { await cmd('Page.navigate', { url: base + path }); await until('document.readyState === "complete" && (document.querySelector("h1") || document.querySelector(".login-card"))'); await until('!document.querySelector(".ui-spinner")'); await delay(200) }
async function size(width, height) { await cmd('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false }); await delay(80) }
async function clickText(text) { await evaluate(`(() => { const node = [...document.querySelectorAll('button')].find(n => n.getClientRects().length && n.textContent.trim() === ${JSON.stringify(text)}); if (!node) throw new Error('Missing button ' + ${JSON.stringify(text)}); node.focus(); node.click() })()`); await delay(80) }

async function fill(id, value) {
  await until(`document.getElementById(${JSON.stringify(id)}) && !document.querySelector('.ui-table .ui-spinner')`)
  if (await evaluate(`document.getElementById(${JSON.stringify(id)})?.getAttribute('role')==='combobox'`)) {
    await evaluate(`document.getElementById(${JSON.stringify(id)}).focus();document.getElementById(${JSON.stringify(id)}).click()`)
    await until('document.querySelector(".ui-dropdown-menu")')
    await evaluate(`(() => {const option=[...document.querySelectorAll('.ui-dropdown-option')].find(n=>n.dataset.value===${JSON.stringify(value)});if(!option)throw new Error('Missing dropdown option');option.click()})()`)
    await until(`document.getElementById(${JSON.stringify(id)})?.value===${JSON.stringify(value)} && !document.querySelector('.ui-table .ui-spinner')`)
    return
  }
  await evaluate(`(() => { const n=document.getElementById(${JSON.stringify(id)}); if (!n) throw new Error('Missing input'); Object.getOwnPropertyDescriptor(n instanceof HTMLSelectElement ? HTMLSelectElement.prototype : HTMLInputElement.prototype, 'value').set.call(n, ${JSON.stringify(value)}); n.dispatchEvent(new Event(n instanceof HTMLSelectElement ? 'change' : 'input', { bubbles:true })); })()`)
  await delay(40)
}
async function screenshot(name) { await fs.writeFile('.local/' + name + '.png', Buffer.from((await cmd('Page.captureScreenshot', { format:'png' })).data,'base64')) }

async function metrics(label) {
  const m = await evaluate(`(() => {
    const main = document.querySelector('.app-scroll');
    const scrolls = [...document.querySelectorAll('body *')].filter(n => n.getClientRects().length && n.clientHeight > 0 && n.scrollHeight > n.clientHeight + 1 && /auto|scroll/.test(getComputedStyle(n).overflowY)).map(n => ({ tag:n.tagName, cls:n.className }));
    return { docX:document.documentElement.scrollWidth > innerWidth + 1, bodyX:document.body.scrollWidth > innerWidth + 1, docY:document.documentElement.scrollHeight > innerHeight + 1, mainX:main && main.scrollWidth > main.clientWidth + 1, scrolls, mainH:main?.clientHeight, headerBottom:document.querySelector('.app-header')?.getBoundingClientRect().bottom }
  })()`)
  check(!m.docX && !m.bodyX && !m.mainX, label + ' no horizontal page overflow', m)
  if (!guest && !['/','/login'].includes(new URL(await evaluate('location.href')).pathname)) {
    check(!m.docY && m.mainH > 0, label + ' document does not scroll', m)
    check(m.scrolls.every(s => s.cls === 'app-scroll' || s.tag === 'NAV'), label + ' only main content scrolls vertically', m)
    const stable = await evaluate(`(() => { const main=document.querySelector('.app-scroll'), header=document.querySelector('.app-header'), sidebar=document.querySelector('.app-sidebar'); const before=[header.getBoundingClientRect().top, sidebar.getBoundingClientRect().top]; main.scrollTop=main.scrollHeight; const after=[header.getBoundingClientRect().top, sidebar.getBoundingClientRect().top]; return { stable:before.every((n,i)=>Math.abs(n-after[i])<1), end:main.scrollTop+main.clientHeight>=main.scrollHeight-1, bodyTop:document.scrollingElement.scrollTop } })()`)
    check(stable.stable && stable.end && stable.bodyTop === 0, label + ' header/sidebar fixed and last content reachable', stable)
  }
}
async function modal(label) {
  await until('document.querySelector("dialog[open] .ui-modal-body")')
  const data = await evaluate(`(() => { const d=document.querySelector('dialog[open]'), body=d.querySelector('.ui-modal-body'), head=d.querySelector('.ui-modal-heading'), footer=d.querySelector('.ui-modal-footer'), main=document.querySelector('.app-scroll'); const filler=document.createElement('div'); filler.style.height='1200px'; body.append(filler); const h=head.getBoundingClientRect().top, f=footer?.getBoundingClientRect().bottom; body.scrollTop=body.scrollHeight; const r=d.getBoundingClientRect(); return { headStable:Math.abs(head.getBoundingClientRect().top-h)<1, footerStable:!footer||Math.abs(footer.getBoundingClientRect().bottom-f)<1, bounds:r.top>=0&&r.bottom<=innerHeight+1, bodyScroll:body.scrollHeight>body.clientHeight&&body.scrollTop>0, dialogScroll:d.scrollHeight>d.clientHeight+1, mainLocked:getComputedStyle(main).overflowY==='hidden', footerVisible:!footer||(footer.getBoundingClientRect().top>=0&&footer.getBoundingClientRect().bottom<=innerHeight+1) } })()`)
  check(data.headStable && data.footerStable && data.bounds && data.bodyScroll && !data.dialogScroll && data.mainLocked && data.footerVisible, label + ' modal body only scrolls; header/footer fixed; background locked', data)
  await evaluate("document.querySelector('dialog[open] .ui-modal-heading button').click()")
  await until('!document.querySelector("dialog[open]")')
  check(await evaluate("getComputedStyle(document.querySelector('.app-scroll')).overflowY === 'auto'"), label + ' background scrolling restored')
}
try {
  for (const dashboardRole of ['ADMIN', 'STAFF']) {
    role = dashboardRole
    statisticsMode = 'loading'
    await cmd('Page.navigate', { url: base + '/dashboard' })
    await until('document.querySelector(".management-dashboard .ui-spinner")')
    check(await evaluate('!document.querySelector(".ui-stat-card")'), dashboardRole + ' dashboard loading never displays placeholder zero KPIs')
    await until('document.querySelectorAll(".ui-stat-card").length===3')
    check(await evaluate('JSON.stringify([...document.querySelectorAll(".ui-stat-card-value")].map(n=>n.textContent))===JSON.stringify(["20","19","1"])'), dashboardRole + ' dashboard uses statistics endpoint values')
    check(await evaluate('JSON.stringify([...document.querySelectorAll(".dashboard-shortcut")].map(n=>n.getAttribute("href")))===JSON.stringify(["/apartments","/households","/residents","/residence-requests"])'), dashboardRole + ' dashboard shortcuts use real management routes')
    statisticsMode = 'error'
    await go('/dashboard')
    check(await evaluate('!!document.querySelector(".management-dashboard [role=alert]")&&!document.querySelector(".ui-stat-card")'), dashboardRole + ' dashboard error does not display zero KPIs')
    statisticsMode = 'ready'
    await clickText('Thử lại')
    await until('document.querySelectorAll(".ui-stat-card").length===3')
    check(await evaluate('!document.querySelector(".management-dashboard [role=alert]")'), dashboardRole + ' dashboard retry restores statistics')
    statisticsMode = 'empty'
    await go('/dashboard')
    check(await evaluate('document.querySelectorAll(".ui-stat-card-value").length===3&&[...document.querySelectorAll(".ui-stat-card-value")].every(n=>n.textContent==="0")&&!!document.querySelector(".ui-page-state--empty")'), dashboardRole + ' dashboard zero totals render genuine empty state')
  }
  statisticsMode = 'ready'
  role = 'RESIDENT'
  const readsBeforeResident = statisticsReads.length
  await go('/dashboard')
  check(await evaluate('!document.querySelector(".management-dashboard")'), 'resident retains own dashboard without management statistics')
  check(statisticsReads.length === readsBeforeResident, 'resident dashboard never requests global apartment statistics')
  if (process.env.LIST_GROUP) {
    await runListGroup(process.env.LIST_GROUP,{go,size,fill,clickText,check,evaluate,until,metrics,screenshot,modal,cmd,base,setRole:value=>{role=value}})
    check(errors.length===0,'list rollout has no uncaught errors',errors)
    check(writes.every(path=>/^\/api\/residence-requests\/\d+\/(?:review|cancel)$/.test(path)||(process.env.LIST_GROUP==='users'&&path==='/api/users')),'all list writes intercepted by explicit account or request fixture',writes)
    console.log('PASS '+results.length+' '+process.env.LIST_GROUP+' list assertions')
  } else if (process.env.HOUSEHOLDS_ONLY === '1') {
    householdsMode='ready'
    for (const managementRole of ['ADMIN','STAFF']) {
      role=managementRole;await size(1366,768);await go('/households')
      check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===20&&document.querySelector(".ui-list-count").textContent.includes("25")'),role+' household total comes from server, not current page')
      await until('document.querySelector(".household-statistics .ui-stat-card-value").textContent!=="—"')
      check(await evaluate('JSON.stringify([...document.querySelectorAll(".household-statistics .ui-stat-card-value")].map(n=>n.textContent))===JSON.stringify(["25","16","9"])'),role+' statistics include all current and historical households across pages')
      check(await evaluate('!document.querySelector(".ui-row-actions button")&&document.querySelectorAll(".household-head-avatar").length===20'),role+' list provides details and small initial avatars')
      check(await evaluate('!["012345678901","8901","Hộ #","head102","Tầng 1"].some(text=>document.querySelector(".ui-table").textContent.includes(text))'),role+' default list hides identity, account, household ID and floor')
      check(await evaluate('document.querySelector(".households-list-panel form")&&!document.querySelector(".household-list-filters")'),role+' search and filters share the table panel')
      await go('/households/11');await clickText('Sửa thông tin hộ');await modal(role+' household edit remains available in details');await go('/households')
    }
    role='ADMIN';await fill('households-page-size','10');await until('document.querySelectorAll(".ui-table tbody tr").length===10')
    check(await evaluate('new URLSearchParams(location.search).get("size")==="10"'),'household page size persists in query')
    await clickText('Sau');await until('new URLSearchParams(location.search).get("page")==="1"&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-table tbody tr .apartment-link").textContent==="112"'),'household pagination fetches next server page')
    await fill('households-search','126');await clickText('Tìm kiếm');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&!document.querySelector(".ui-spinner")')
    check(await evaluate('new URLSearchParams(location.search).get("page")==="0"&&document.querySelector(".ui-table tbody tr .apartment-link").textContent==="126"'),'household search resets pagination and filters through API')
    await fill('households-search','012345678901');await clickText('Tìm kiếm');await until('!document.querySelector(".ui-spinner")&&document.querySelector(".ui-list-count").textContent.includes("25")')
    check(await evaluate('!document.querySelector(".ui-table").textContent.includes("012345678901")'),'CCCD remains searchable without appearing in rows')
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    await fill('households-active','false');await until('!document.querySelector(".ui-spinner")&&document.querySelectorAll(".ui-table tbody tr").length===9')
    check(await evaluate('!document.querySelector(".ui-row-actions button")'),'moved-out filter has read-only rows')
    await fill('households-sort','createdAt,desc');await until('new URLSearchParams(location.search).get("sort")==="createdAt,desc"&&!document.querySelector(".ui-spinner")')
    check(householdQueries.some(query=>query.includes('sort=createdAt%2Cdesc')),'household sort is passed to API')
    await fill('households-search','no-match');await clickText('Tìm kiếm');await until('document.querySelector(".ui-page-state--empty")')
    check(await evaluate('!document.querySelector(".household-list-pagination")'),'empty households hide pagination')
    householdsMode='error';await go('/households');check(await evaluate('!!document.querySelector(".ui-page-state--error")&&!document.querySelector(".household-list-pagination")'),'household list error exposes retry without fake pagination')
    householdsMode='ready';await clickText('Thử lại');await until('document.querySelectorAll(".ui-table tbody tr").length===20')
    check(await evaluate('!!document.querySelector(".household-list-pagination")'),'retry restores household rows and pagination')
    householdsMode='loading';await cmd('Page.navigate',{url:base+'/households'});await until('document.querySelector(".ui-spinner")')
    check(await evaluate('!document.querySelector(".household-list-pagination")'),'loading households hide stale pagination');await until('document.querySelectorAll(".ui-table tbody tr").length===20');householdsMode='ready'
    await go('/households?createForApartmentId=1');await until('document.querySelector(".intake-page")')
    check(await evaluate('document.getElementById("household-apartmentId").value==="1"'),'legacy createForApartmentId query still opens preselected intake')
    await clickText('Hủy');await until('!document.querySelector(".intake-page")&&!location.search')
    check(await evaluate('!!document.querySelector(".households-list-page")'),'cancel intake restores household list and clears create query')
    for (const [w,h] of [[1366,768],[1440,900],[1920,1080],[768,1024],[390,844],[1093,614],[911,512]]) {
      await size(w,h);await go('/households');await metrics(`household list ${w}x${h}`)
      check(await evaluate('[...document.querySelectorAll(".household-list-action")].every(n=>n.scrollWidth<=n.clientWidth+1)'),`household action content fits buttons ${w}x${h}`)
      await evaluate('document.querySelector(".app-scroll").scrollTop=0')
      if (w === 1440) check(await evaluate('document.querySelector(".ui-table tbody tr").getBoundingClientRect().bottom<innerHeight&&document.querySelector(".ui-filter-bar").getBoundingClientRect().top>document.querySelector(".app-header").getBoundingClientRect().bottom'),'household toolbar and first data row visible on opening at 1440x900')
      check(await evaluate('document.querySelector("h1").getBoundingClientRect().top>=document.querySelector(".app-header").getBoundingClientRect().bottom'),`household title clears fixed header ${w}x${h}`)
      await screenshot(`households-modern-${w}`)
    }
    role='RESIDENT';await go('/households');check(await evaluate('!document.querySelector(".households-list-page")&&document.body.textContent.includes("Không có quyền")'),'resident cannot access management household list')
    check(errors.length===0,'household list has no uncaught browser errors',errors);check(writes.length===0,'household list checks never write business data',writes)
    console.log('PASS '+results.length+' household list assertions')
  } else if (process.env.SELECTS_ONLY === '1') {
    role='ADMIN'
    const press = async (key, code, vk) => { await cmd('Input.dispatchKeyEvent',{type:'keyDown',key,code,windowsVirtualKeyCode:vk});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key,code,windowsVirtualKeyCode:vk}) }
    const inspectMenu = async (id, inDialog=false) => {
      await until(`document.getElementById(${JSON.stringify(id)}) && !document.querySelector('.ui-table .ui-spinner')`)
      await evaluate(`document.getElementById(${JSON.stringify(id)}).focus();document.getElementById(${JSON.stringify(id)}).click()`)
      await until('document.querySelector(".ui-dropdown-menu:popover-open")')
      check(await evaluate('(() => {const r=document.querySelector(".ui-dropdown-menu").getBoundingClientRect();return r.top>=0&&r.left>=0&&r.right<=innerWidth&&r.bottom<=innerHeight})()'),id+' popup fits viewport')
      if(inDialog) {
        check(await evaluate('!!document.querySelector(".ui-dropdown-menu").closest("dialog[open]")'),id+' popup belongs to active dialog')
        check(await evaluate('(() => {const n=document.querySelector(".ui-dropdown-option"),r=n.getBoundingClientRect();return n.contains(document.elementFromPoint(r.left+r.width/2,r.top+r.height/2))})()'),id+' options appear above dialog without clipping')
        if(id==='managed-role') { await delay(200);await screenshot(`shared-dropdown-modal-${await evaluate('innerWidth')}`) }
      }
      await press('Escape','Escape',27)
      check(await evaluate('!document.querySelector(".ui-dropdown-menu")'),id+' Escape closes only popup')
      if(inDialog) check(await evaluate('!!document.querySelector("dialog[open]")'),id+' Escape keeps parent modal open')
    }
    await size(1366,768)
    await go('/users')
    for(const [id,value] of [['users-role','STAFF'],['users-status','ACTIVE'],['users-sort','fullName,asc'],['users-page-size','10']]) {
      await inspectMenu(id);await fill(id,value);check(await evaluate(`document.getElementById(${JSON.stringify(id)}).value===${JSON.stringify(value)}`),id+' preserves value handler')
    }
    await clickText('Cấp tài khoản');await inspectMenu('managed-role',true)
    await evaluate('document.getElementById("managed-role").focus();document.getElementById("managed-role").click()');await until('document.querySelector(".ui-dropdown-menu:popover-open")')
    check(await evaluate('!document.querySelector(".ui-dropdown-option[data-value=RESIDENT]")'),'direct creation excludes resident role')
    const rolePoint=await evaluate('(() => {const r=document.querySelector(".ui-dropdown-option[data-value=ADMIN]").getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2}})()')
    await cmd('Input.dispatchMouseEvent',{type:'mousePressed',...rolePoint,button:'left',clickCount:1});await cmd('Input.dispatchMouseEvent',{type:'mouseReleased',...rolePoint,button:'left',clickCount:1})
    await until('document.getElementById("managed-role").value==="ADMIN"&&!document.querySelector(".ui-dropdown-menu")')
    check(await evaluate('document.getElementById("managed-role").value==="ADMIN"'),'account editor pointer selection updates role inside dialog')
    await screenshot('dropdown-account-modal');await clickText('Hủy')
    await go('/households')
    for(const [id,value] of [['households-active','false'],['households-sort','createdAt,desc'],['households-page-size','10']]) {
      await inspectMenu(id);await fill(id,value);check(await evaluate(`document.getElementById(${JSON.stringify(id)}).value===${JSON.stringify(value)}`),id+' preserves value handler')
    }
    await go('/residents')
    for(const [id,value] of [['residents-apartment','1'],['residents-household','11'],['residents-active','false'],['residents-sort','birthDate,asc'],['residents-page-size','10']]) {
      await inspectMenu(id);await fill(id,value);check(await evaluate(`document.getElementById(${JSON.stringify(id)}).value===${JSON.stringify(value)}`),id+' preserves value handler')
    }
    await clickText('Thêm nhân khẩu');await inspectMenu('resident-householdId',true);await fill('resident-householdId','11');await inspectMenu('resident-gender',true)
    check(await evaluate('!document.getElementById("resident-gender").parentElement.querySelector("select[hidden][required]").checkValidity()'),'required dropdown retains native form validity')
    await fill('resident-gender','FEMALE');check(await evaluate('document.getElementById("resident-gender").parentElement.querySelector("select[hidden][required]").checkValidity()'),'selecting required value restores form validity');await clickText('Hủy')
    await go('/households/11');await clickText('Đổi chủ hộ');await inspectMenu('previous-head-relationship',true);await clickText('Hủy')
    role='RESIDENT';await go('/my-household');await clickText('Thêm thành viên');await inspectMenu('own-gender',true);await fill('own-gender','FEMALE');await inspectMenu('own-relationship',true);await fill('own-relationship','Con');await clickText('Hủy bỏ')
    role='STAFF';await go('/users');check(await evaluate('document.getElementById("users-role").disabled'),'STAFF role filter remains locked')
    check(await evaluate('![...document.querySelectorAll("button")].some(n=>n.textContent.includes("Cấp tài khoản"))'),'STAFF cannot create accounts directly')
    role='ADMIN';await size(390,844);await go('/users');await inspectMenu('users-status');await clickText('Cấp tài khoản');await inspectMenu('managed-role',true);await screenshot('dropdown-account-modal-mobile');await clickText('Hủy')
    await go('/tests/intake-browser.html');await until('document.getElementById("result")?.textContent.startsWith("PASS")||document.getElementById("result")?.textContent.startsWith("FAIL")')
    check(await evaluate('document.getElementById("result").textContent.startsWith("PASS")'),'intake fixture completes validation, draft and atomic submit regression',await evaluate('document.getElementById("result").textContent'))
    check(errors.length===0,'all-page dropdown checks have no uncaught browser errors',errors)
    check(writes.length===0,'all-page dropdown checks never send business writes',writes)
    console.log('PASS '+results.length+' shared dropdown assertions')
  } else if (process.env.APARTMENT_FORM_ONLY === '1') {
    role='ADMIN';await size(1366,768);await go('/apartments');await clickText('Thêm căn hộ')
    await until('document.activeElement.id==="apartment-code"')
    const formFrame = () => evaluate(`JSON.stringify([...document.querySelectorAll('dialog[open],#apartment-form input,.apartment-form-note')].map(n=>{
      const s=getComputedStyle(n),r=n.getBoundingClientRect();return {id:n.id,border:s.borderColor,outline:s.outline,shadow:s.boxShadow,width:r.width,height:r.height};
    }))`)
    const moveAcrossForm = async label => {
      await cmd('Input.dispatchMouseEvent',{type:'mouseMoved',x:1,y:1});await delay(200)
      const before=await formFrame()
      for (const selector of ['#apartment-code','#apartment-floor','#apartment-area','dialog[open] .ui-modal-heading']) {
        const point=await evaluate(`(() => {const r=document.querySelector(${JSON.stringify(selector)}).getBoundingClientRect();return {x:r.x+r.width/2,y:r.y+r.height/2}})()`)
        await cmd('Input.dispatchMouseEvent',{type:'mouseMoved',...point});await delay(200)
        const after=await formFrame()
        check(after===before,`${label}: field and modal frames stable over ${selector}`,{before:JSON.parse(before),after:JSON.parse(after)})
      }
      await cmd('Input.dispatchMouseEvent',{type:'mouseMoved',x:1,y:1});await delay(200)
      check(await formFrame()===before,`${label}: frames remain stable after pointer leaves modal`)
    }
    await moveAcrossForm('focused create form')
    check(await evaluate('document.querySelectorAll("#apartment-form input[required]").length===3'), 'apartment form contains three required fields')
    const submitApartment = async () => { await evaluate('document.querySelector("#apartment-form").requestSubmit()');await delay(100) }
    await submitApartment()
    check(await evaluate('document.querySelectorAll("#apartment-form input[aria-invalid=true]").length===3 && document.activeElement.id==="apartment-code"'), 'empty submit shows field errors and focuses first invalid field')
    check(apartmentSubmissions.length===0, 'invalid form never sends mutation')
    await moveAcrossForm('invalid create form')
    await fill('apartment-code',' A-NEW ');await fill('apartment-floor','31');await fill('apartment-area','0');await submitApartment()
    check(await evaluate('document.activeElement.id==="apartment-floor"&&document.querySelectorAll("#apartment-form input[aria-invalid=true]").length===2'), 'invalid floor and area rejected before API')
    await fill('apartment-floor','12');await fill('apartment-area','70,50');apartmentFormMode='field-error';await submitApartment()
    await until('document.querySelector(".apartment-form-error")')
    check(await evaluate('document.getElementById("apartment-code").getAttribute("aria-invalid")==="true"&&document.getElementById("apartment-area").value==="70,50"'), 'server field errors preserve draft and link code error')
    check(apartmentSubmissions.at(-1).payload.code==='A-NEW'&&apartmentSubmissions.at(-1).payload.floor===12&&apartmentSubmissions.at(-1).payload.area==='70.50', 'create payload trims code and preserves decimal area as string')
    check(Object.keys(apartmentSubmissions.at(-1).headers).some(key=>key.toLowerCase()==='x-csrf-token'), 'apartment submission sends CSRF token')
    apartmentFormMode='failure';await fill('apartment-code','A-NEW-2');await submitApartment();await until('document.querySelector(".apartment-form-error")')
    check(await evaluate('document.getElementById("apartment-code").value==="A-NEW-2"&&!!document.querySelector("dialog[open]")'), 'general server error keeps modal and entered data')
    apartmentFormMode='pending';const beforePending=apartmentSubmissions.length
    await evaluate('document.querySelector("#apartment-form").requestSubmit();document.querySelector("#apartment-form").requestSubmit()')
    await until('document.querySelector("#apartment-form[aria-busy=true]")')
    check(await evaluate('[...document.querySelectorAll("dialog[open] input,dialog[open] button")].every(n=>n.disabled)'), 'pending save disables fields, close and submit')
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
    check(await evaluate('!!document.querySelector("dialog[open]")'), 'Escape cannot dismiss pending apartment save')
    await until('document.querySelector("#apartment-form[aria-busy=true]")')
    for (let i=0;i<100&&!releaseApartmentSave;i++) await delay(10)
    releaseApartmentSave?.()
    await until('!document.querySelector("dialog[open]")')
    check(apartmentSubmissions.length===beforePending+1, 'duplicate submit sends exactly one request')
    check(await evaluate('document.querySelector(".profile-success").textContent.includes("A-NEW-2")'), 'successful create closes modal and reports saved code')
    await until('document.querySelector(".ui-row-actions button")')
    await evaluate('document.querySelector(".ui-row-actions button").focus();document.querySelector(".ui-row-actions button").click()');await until('document.getElementById("apartment-code")')
    check(await evaluate('document.getElementById("apartment-code").value==="101"&&document.getElementById("apartment-area").value==="100"'), 'edit form preloads existing code and decimal string')
    await moveAcrossForm('focused edit form')
    apartmentFormMode='success';await fill('apartment-code','101-MOD');await submitApartment();await until('!document.querySelector("dialog[open]")')
    check(apartmentSubmissions.at(-1).method==='PUT'&&apartmentSubmissions.at(-1).path==='/api/apartments/1', 'edit uses existing PUT endpoint and apartment id')
    for (const [w,h] of [[1366,768],[1440,900],[1920,1080],[768,1024],[390,844],[720,450]]) {
      await size(w,h);await go('/apartments');await clickText('Thêm căn hộ');await until('document.getElementById("apartment-code")')
      check(await evaluate('document.querySelector("dialog[open]").scrollWidth<=document.querySelector("dialog[open]").clientWidth+1'),`apartment form has no horizontal overflow ${w}x${h}`)
      await screenshot(`apartment-form-modern-${w}`);await modal(`apartment form ${w}x${h}`)
    }
    role='STAFF';await go('/apartments');await clickText('Thêm căn hộ');await until('document.getElementById("apartment-code")');check(await evaluate('!!document.querySelector("#apartment-form")'),'STAFF retains apartment form access');await clickText('Hủy')
    check(errors.length===0,'apartment form has no uncaught browser errors',errors)
    check(writes.every(path=>/^\/api\/apartments(?:\/\d+)?$/.test(path)),'all apartment writes are intercepted by explicit form fixture',writes)
    console.log('PASS '+results.length+' apartment form assertions')
  } else if (process.env.APARTMENT_DETAIL_ONLY === '1') {
    for (const managementRole of ['ADMIN','STAFF']) {
      role=managementRole; await go('/apartments/2?q=102&floor=1&page=0')
      await until('document.querySelector("#apartment-history-title") && !document.querySelector(".ui-spinner")')
      check(await evaluate('document.querySelector("h1").textContent==="Căn hộ 102" && document.querySelector(".apartment-head h3").textContent==="Nguyễn Văn An"'), role+' occupied detail shows correct apartment and household')
      check(await evaluate('document.querySelector(".apartment-current-household > a").getAttribute("href")==="/households/11"'), role+' occupied detail links to actual household')
      check(await evaluate('!document.querySelector(".apartment-vacant-state")'), role+' occupied detail has no intake action')
      check(await evaluate('document.querySelector(".apartment-breadcrumb a").getAttribute("href")==="/apartments?q=102&floor=1&page=0"'), role+' back link preserves list query')
      await clickText('Chỉnh sửa'); await modal(role+' detail edit modal')
      await go('/apartments/1');await clickText('Tiếp nhận hộ gia đình');await until('document.querySelector(".workspace-page .intake-page")')
      check(await evaluate('document.getElementById("household-apartmentId").value==="1"&&document.getElementById("household-apartmentId").disabled'), role+' intake preselects and locks the vacant apartment')
      await metrics(role+' intake opened from detail');await clickText('Hủy')
      await until('!document.querySelector(".intake-page")')
      check(await evaluate('!!document.querySelector(".apartment-vacant-state")'), role+' cancelling intake restores vacant apartment detail')
    }
    role='ADMIN';historyMode='empty';await go('/apartments/1')
    await until('document.querySelector(".ui-page-state--empty")')
    check(await evaluate('document.body.textContent.includes("Chưa có lịch sử cư trú")'), 'empty history is explicit')
    historyMode='error';await go('/apartments/2');await until('document.querySelector(".ui-page-state--error")')
    check(await evaluate('!!document.querySelector(".apartment-current-household")'), 'history error preserves current household information')
    historyMode='ready';await clickText('Thử lại');await until('!document.querySelector(".ui-page-state--error")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('!!document.querySelector("#apartment-history-title")'), 'history retry recovers independently')
    detailMode='loading';await cmd('Page.navigate',{url:base+'/apartments/2'});await until('document.querySelector(".ui-spinner")')
    check(await evaluate('!document.querySelector(".apartment-basic-facts")'), 'detail loading does not display stale apartment')
    await until('document.querySelector(".apartment-basic-facts")');detailMode='ready'
    detailMode='forbidden';await cmd('Page.navigate',{url:base+'/apartments/2'});await until('document.querySelector(".ui-page-state--error")')
    check(await evaluate('document.body.textContent.includes("Bạn không có quyền truy cập căn hộ này.")&&!document.querySelector(".apartment-basic-facts")'), 'forbidden detail hides apartment data')
    detailMode='ready';await clickText('Thử lại');await until('document.querySelector(".apartment-basic-facts")')
    for (const [w,h] of [[1366,768],[1440,900],[1920,1080],[768,1024],[390,844]]) {
      await size(w,h)
      for (const id of ['1','2']) {
        await go('/apartments/'+id);await metrics(`apartment detail ${id} ${w}x${h}`)
        await evaluate('document.querySelector(".app-scroll").scrollTop=0');await screenshot(`apartment-detail-modern-${id}-${w}`)
      }
    }
    role='RESIDENT';const beforePrivate=privateApartmentReads.length;await go('/apartments/2')
    check(await evaluate('!!document.querySelector(".apartment-current-household")&&!document.querySelector("#apartment-history-title")&&!document.querySelector(".apartment-detail-summary button")&&!document.querySelector(".apartment-current-household > a")'), 'resident sees own household without management actions or history')
    check(privateApartmentReads.length===beforePrivate, 'resident detail never requests history or event endpoints')
    check(errors.length===0,'detail has no uncaught browser errors',errors)
    check(writes.length===0,'detail checks never write business data',writes)
    console.log('PASS '+results.length+' apartment detail assertions')
  } else if (process.env.APARTMENTS_ONLY === '1') {
    apartmentMode = 'ready'
    for (const managementRole of ['ADMIN','STAFF']) {
      role = managementRole
      await go('/apartments')
      check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===20 && !!document.querySelector(".apartments-filters")'), role + ' apartment list and filters available')
      check(await evaluate('[...document.querySelectorAll(".ui-row-actions")].every(n=>n.querySelectorAll("a,button").length===2)'), role + ' each row has only detail and edit actions')
    }
    role = 'ADMIN'
    await evaluate('document.querySelectorAll(".ui-stat-card-trigger")[2].click()')
    await until('new URLSearchParams(location.search).get("occupancy")==="VACANT" && document.querySelectorAll(".ui-table tbody tr").length===1')
    check(await evaluate('document.querySelectorAll(".ui-stat-card-trigger")[2].getAttribute("aria-pressed")==="true"'), 'vacant StatCard applies existing filter')
    await evaluate('document.querySelectorAll(".ui-stat-card-trigger")[1].click()')
    await until('new URLSearchParams(location.search).get("occupancy")==="OCCUPIED" && document.querySelectorAll(".ui-table tbody tr").length===19')
    await evaluate('document.querySelectorAll(".ui-stat-card-trigger")[0].click()')
    await until('!new URLSearchParams(location.search).get("occupancy") && document.querySelectorAll(".ui-table tbody tr").length===20')
    await evaluate('document.getElementById("apartments-occupancy").focus();document.getElementById("apartments-occupancy").click()')
    await until('document.querySelector(".ui-dropdown-menu")')
    check(await evaluate('document.querySelectorAll("[role=option][aria-selected=true]").length===1&&!!document.querySelector("[role=option][aria-selected=true] svg")'), 'dropdown marks current selection with a check icon')
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'End',code:'End',windowsVirtualKeyCode:35});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'End',code:'End',windowsVirtualKeyCode:35})
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13})
    await until('new URLSearchParams(location.search).get("occupancy")==="VACANT"&&!document.querySelector(".ui-spinner")')
    check(await evaluate('!document.querySelector(".ui-dropdown-menu")&&document.activeElement.id==="apartments-occupancy"'), 'End and Enter select last option and keep trigger focus')
    await evaluate('document.getElementById("apartments-occupancy").click()');await until('document.querySelector(".ui-dropdown-menu")')
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
    check(await evaluate('!document.querySelector(".ui-dropdown-menu")&&new URLSearchParams(location.search).get("occupancy")==="VACANT"'), 'Escape dismisses dropdown without changing selection')
    await evaluate('document.getElementById("apartments-occupancy").click()');await until('document.querySelector(".ui-dropdown-menu")')
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Tab',code:'Tab',windowsVirtualKeyCode:9});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Tab',code:'Tab',windowsVirtualKeyCode:9})
    check(await evaluate('!document.querySelector(".ui-dropdown-menu")&&document.activeElement.id==="apartments-sort"'), 'Tab dismisses dropdown and advances to next field')
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    await evaluate('document.getElementById("apartments-occupancy").focus();document.getElementById("apartments-occupancy").click()');await until('document.querySelector(".ui-dropdown-menu")')
    const occupiedPoint=await evaluate('(() => {const r=document.querySelector(".ui-dropdown-option[data-value=OCCUPIED]").getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2}})()')
    await cmd('Input.dispatchMouseEvent',{type:'mousePressed',...occupiedPoint,button:'left',clickCount:1});await cmd('Input.dispatchMouseEvent',{type:'mouseReleased',...occupiedPoint,button:'left',clickCount:1})
    await until('new URLSearchParams(location.search).get("occupancy")==="OCCUPIED"&&!document.querySelector(".ui-spinner")')
    check(await evaluate('!document.querySelector(".ui-dropdown-menu")&&document.activeElement.id==="apartments-occupancy"'),'pointer selection updates filter and restores focus')
    await evaluate('document.getElementById("apartments-sort").focus()')
    for (const key of ['t','a']) {
      await cmd('Input.dispatchKeyEvent',{type:'keyDown',key,text:key});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key})
    }
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13})
    await until('new URLSearchParams(location.search).get("sort")==="floor,asc"&&document.getElementById("apartments-sort").textContent.includes("Tầng tăng dần")&&!document.querySelector(".ui-spinner")')
    check(await evaluate('document.getElementById("apartments-sort").textContent.includes("Tầng tăng dần")'),'multi-character typeahead matches Vietnamese option without accents')
    await clickText('Xóa bộ lọc');await until('!location.search&&!document.querySelector(".ui-spinner")')
    await fill('apartments-page-size','10'); await until('document.querySelectorAll(".ui-table tbody tr").length===10')
    check(await evaluate('location.search.includes("size=10")'), 'apartment page size reflected in URL')
    await clickText('Sau'); await until('new URLSearchParams(location.search).get("page")==="1" && !document.querySelector(".ui-spinner")')
    check(await evaluate('document.querySelector(".ui-table tbody tr td").textContent==="111"'), 'apartment pagination loads server second page')
    check(await evaluate('document.querySelector(".ui-row-actions a").getAttribute("href").includes("page=1")'), 'apartment details preserve list query')
    await fill('apartments-search','101'); await clickText('Tìm kiếm')
    await until('document.querySelectorAll(".ui-table tbody tr").length===1 && !document.querySelector(".ui-spinner")')
    check(await evaluate('new URLSearchParams(location.search).get("page")==="0" && document.querySelector(".ui-table tbody tr td").textContent==="101"'), 'search uses API filter and resets page')
    check(await evaluate('document.querySelector(".ui-stat-card-value").textContent==="20"'), 'global KPI remains independent of one filtered row')
    await fill('apartments-floor','31'); const beforeInvalid = apartmentQueries.length; await clickText('Tìm kiếm')
    check(await evaluate('document.getElementById("apartments-floor").getAttribute("aria-invalid")==="true"'), 'invalid floor has linked field error')
    check(apartmentQueries.length===beforeInvalid, 'invalid floor never sends a list request')
    await clickText('Xóa bộ lọc'); await until('!location.search && !document.querySelector(".ui-spinner")')
    await fill('apartments-occupancy','VACANT'); await until('!document.querySelector(".ui-spinner") && document.querySelectorAll(".ui-table tbody tr").length===1')
    check(await evaluate('document.querySelector(".ui-badge").textContent==="Còn trống"'), 'occupancy filter returns vacant apartments')
    await fill('apartments-sort','area,desc'); await until('new URLSearchParams(location.search).get("sort")==="area,desc" && !document.querySelector(".ui-spinner")')
    check(apartmentQueries.at(-1).includes('sort=area%2Cdesc'), 'sorting sent to server')
    await fill('apartments-search','no-match'); await clickText('Tìm kiếm'); await until('document.querySelector(".ui-page-state--empty")')
    check(await evaluate('!document.querySelector(".ui-pagination")'), 'empty filter results hide pagination')
    apartmentMode = 'error'; await go('/apartments')
    check(await evaluate('!!document.querySelector(".ui-table .ui-page-state--error") && !document.querySelector(".ui-pagination")'), 'list error hides pagination and exposes retry')
    apartmentMode = 'ready'; await clickText('Thử lại'); await until('document.querySelectorAll(".ui-table tbody tr").length===20')
    check(await evaluate('!!document.querySelector(".ui-pagination")'), 'retry restores list pagination')
    apartmentMode = 'loading'; await cmd('Page.navigate',{url:base+'/apartments'}); await until('document.querySelector(".ui-table .ui-spinner")')
    check(await evaluate('!document.querySelector(".ui-pagination")'), 'loading list hides pagination')
    await until('document.querySelectorAll(".ui-table tbody tr").length===20'); apartmentMode='ready'
    await clickText('Thêm căn hộ'); await modal('existing apartment create form')
    await evaluate('document.querySelector(".ui-row-actions button").focus();document.querySelector(".ui-row-actions button").click()');await modal('existing apartment edit form')
    for (const [w,h] of [[1366,768],[1440,900],[1920,1080],[768,1024],[390,844]]) {
      await size(w,h);await go('/apartments');await metrics(`apartment list ${w}x${h}`)
      check(await evaluate(`(() => {
        const actions = [...document.querySelectorAll('.ui-row-actions a,.ui-row-actions button')];
        return actions.length > 0 && actions.every(action => {
          const box = action.getBoundingClientRect(), iconBox = action.querySelector('svg').getBoundingClientRect();
          const css = getComputedStyle(action), peer = getComputedStyle(actions[0]);
          return box.width === 36 && box.height === 36 && iconBox.width >= 17 &&
            Math.abs(iconBox.left + iconBox.width / 2 - box.left - box.width / 2) < 1 &&
            css.color === peer.color && css.backgroundColor === peer.backgroundColor &&
            css.borderRadius === peer.borderRadius && css.textDecorationLine === 'none' && !action.hasAttribute('title');
        });
      })()`), `apartment icon actions share size, alignment and styles at ${w}x${h}`)
      await cmd('Emulation.setFocusEmulationEnabled', { enabled: true })
      await evaluate('document.activeElement.blur();document.querySelector(".ui-row-actions a").focus()')
      await until('document.querySelector("[role=tooltip]")?.textContent === "Xem chi tiết"')
      check(await evaluate('document.querySelectorAll("[role=tooltip]").length===1'), 'one shared tooltip on keyboard focus')
      await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape'})
      await evaluate('document.querySelector(".app-scroll").scrollTop=0')
      if (w === 1440) check(await evaluate('document.querySelector(".ui-table tbody tr").getBoundingClientRect().bottom<innerHeight&&document.querySelector("h1").getBoundingClientRect().top>=document.querySelector(".app-header").getBoundingClientRect().bottom'),'apartment title and first data row visible on opening at 1440x900')
      await screenshot(`apartments-modern-${w}`)
      await evaluate('document.getElementById("apartments-occupancy").focus();document.getElementById("apartments-occupancy").click()');await until('document.querySelector(".ui-dropdown-menu")')
      check(await evaluate('(() => {const r=document.querySelector(".ui-dropdown-menu").getBoundingClientRect();return r.left>=0&&r.right<=innerWidth&&r.top>=0&&r.bottom<=innerHeight})()'),`dropdown stays inside viewport ${w}x${h}`)
      await delay(200);await screenshot(`apartment-dropdown-modern-${w}`)
      await cmd('Input.dispatchMouseEvent',{type:'mousePressed',x:2,y:2,button:'left',clickCount:1});await cmd('Input.dispatchMouseEvent',{type:'mouseReleased',x:2,y:2,button:'left',clickCount:1})
      check(await evaluate('!document.querySelector(".ui-dropdown-menu")'),`outside click closes dropdown ${w}x${h}`)
    }
    await evaluate('document.getElementById("apartments-page-size").scrollIntoView({block:"end"});document.getElementById("apartments-page-size").focus();document.getElementById("apartments-page-size").click()');await until('document.querySelector(".ui-dropdown-menu")')
    check(await evaluate('document.querySelector(".ui-dropdown-menu").getBoundingClientRect().bottom<=document.getElementById("apartments-page-size").getBoundingClientRect().top'),'page-size menu opens upward near viewport bottom')
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
    role='RESIDENT';const beforeResidentStats=statisticsReads.length;await go('/apartments')
    check(await evaluate('!document.querySelector(".apartments-filters")&&!document.querySelector(".apartment-statistics")&&!document.querySelector(".ui-row-actions button")'), 'resident has no management controls or global KPIs')
    check(await evaluate('document.querySelectorAll(".ui-row-actions a").length===1'), 'resident can open own apartment detail')
    check(statisticsReads.length===beforeResidentStats, 'resident list never requests global statistics')
    check(errors.length===0,'apartment list has no uncaught browser errors',errors)
    check(writes.length===0,'apartment list checks never write business data',writes)
    console.log('PASS '+results.length+' apartment list assertions')
  } else if (process.env.DASHBOARD_ONLY === '1') {
    role = 'ADMIN'
    for (const [w,h] of [[1366,768],[1440,900],[1920,1080],[768,1024],[390,844]]) {
      await size(w,h); await go('/dashboard'); await metrics(`dashboard ${w}x${h}`)
      await evaluate('document.querySelector(".app-scroll").scrollTop=0')
      await screenshot(`dashboard-modern-${w}`)
    }
    check(errors.length===0, 'dashboard has no uncaught browser errors', errors)
    check(writes.length===0, 'dashboard never writes business data', writes)
    console.log('PASS ' + results.length + ' dashboard assertions')
  } else {
  const routes = { ADMIN: ['/dashboard','/profile','/users','/apartments','/apartments/1','/apartments/2','/households','/households/11','/residents','/residence-requests','/dev/ui','/403','/missing'], STAFF: ['/dashboard','/profile','/users','/apartments','/apartments/1','/apartments/2','/households','/households/11','/residents','/residence-requests','/403','/missing'], RESIDENT: ['/dashboard','/profile','/apartments','/apartments/2','/my-household','/my-requests','/403','/missing'] }
  if (process.env.LAYOUT_DETAILS_ONLY !== '1') for (const [name, paths] of Object.entries(routes)) {
    role=name
    for (const [w,h] of [[1366,768],[1920,1080],[768,700],[390,844],[320,568],[720,450]]) {
      await size(w,h)
      for (const path of paths) { await go(path); await metrics(`${role} ${w}x${h} ${path}`) }
    }
  }
  role='ADMIN'; await size(1440,900); await go('/apartments/1'); await clickText('Tiếp nhận hộ gia đình'); await until('document.querySelector(".workspace-page .intake-page")')
  await metrics('intake desktop')
  check(await evaluate("getComputedStyle(document.querySelector('.app-scroll > .app-content:not(.workspace-page)')).display === 'none'"), 'intake replaces underlying detail instead of nesting a scrollport')
  await evaluate("document.querySelector('.sidebar-collapse').click()")
  await metrics('intake collapsed sidebar')
  await size(390,844); await metrics('intake mobile'); await clickText('Tiếp tục')
  await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Chủ hộ")')
  await metrics('intake owner mobile')
  for (const [id,value] of Object.entries({ 'household-account-username':'layouthead', 'household-account-password':'Not-saved-2026', 'household-representative-fullName':'Nguyễn Văn An', 'household-representative-birthDate':'1985-05-01', 'household-representative-gender':'MALE', 'household-representative-identityNumber':'012345678901' })) await fill(id,value)
  await clickText('Tiếp tục'); await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Thành viên")')
  for (let i=0;i<3;i++) {
    await clickText('+ Thêm thành viên')
    for (const [id,value] of Object.entries({ 'intake-member-fullName':'Thành viên ' + i, 'intake-member-birthDate':'2010-01-01', 'intake-member-gender':'FEMALE', 'intake-member-identityNumber':'01234567890' + (i+2) })) await fill(id,value)
    await clickText('Lưu thành viên')
  }
  await metrics('intake member table mobile')
  check(await evaluate("(() => {const t=document.querySelector('.intake-table');t.scrollLeft=100;return t.scrollLeft>0})()"), 'wide intake table scrolls horizontally in its own region')
  await clickText('Tiếp tục'); await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Xác nhận")')
  await metrics('intake confirmation mobile'); await screenshot('layout-intake-mobile')
  await size(720,450); await metrics('intake confirmation 200-percent-equivalent viewport')
  await size(1440,900); await metrics('intake confirmation desktop'); await screenshot('layout-intake-desktop')
  await clickText('Hủy')
  await go('/apartments'); await size(390,844)
  check(await evaluate("(() => {const t=document.querySelector('.ui-table-region');t.scrollLeft=100;return t.scrollLeft>0})()"), 'wide data table scrolls horizontally inside its own region')
  await evaluate("document.getElementById('mobile-menu-toggle').click()")
  await until("document.activeElement === document.querySelector('#app-sidebar nav a')")
  check(await evaluate("document.querySelector('.app-scroll').inert && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='hidden' && document.querySelector('.app-sidebar').getBoundingClientRect().bottom<=innerHeight+1"), 'mobile menu remains inside viewport and locks the workspace')
  await cmd('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9, modifiers: 8 })
  await cmd('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9, modifiers: 8 })
  check(await evaluate("document.activeElement.id==='mobile-menu-toggle'"), 'Shift+Tab wraps from first mobile link to menu toggle')
  await cmd('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
  await cmd('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
  check(await evaluate("document.activeElement===document.querySelector('#app-sidebar nav a')"), 'Tab wraps from toggle into mobile navigation')
  await cmd('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 })
  await cmd('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 })
  await until("!document.querySelector('.mobile-menu-backdrop')")
  check(await evaluate("document.activeElement.id==='mobile-menu-toggle'"), 'Escape closes menu and restores toggle focus')
  await evaluate("document.getElementById('mobile-menu-toggle').click()")
  await until("document.querySelector('.mobile-menu-backdrop')")
  await evaluate("document.querySelector('.mobile-menu-backdrop').click()")
  await until("!document.querySelector('.mobile-menu-backdrop')")
  check(await evaluate("!document.querySelector('.app-scroll').inert && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='auto'"), 'closing mobile menu restores workspace scrolling')
  check(await evaluate("document.activeElement.id==='mobile-menu-toggle'"), 'backdrop close restores toggle focus')
  await evaluate("document.querySelector('.app-scroll').scrollTop=500;document.querySelector('nav a[href=\"/profile\"]').click()")
  await until('document.querySelector(".profile-actions")')
  check(await evaluate("document.querySelector('.app-scroll').scrollTop===0"), 'client-side route changes reset main scroll position')
  check(await evaluate("getComputedStyle(document.querySelector('.app-scroll'),'::-webkit-scrollbar').width==='6px'"), 'shared Chromium scrollbar is 6px')
  await cmd('Input.dispatchMouseEvent',{type:'mouseMoved',x:1,y:1});await delay(100)
  const workspaceWidth = await evaluate('document.querySelector(".app-scroll").clientWidth')
  const workspacePoint = await evaluate('(() => {const r=document.querySelector(".app-scroll").getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+10}})()')
  await cmd('Input.dispatchMouseEvent',{type:'mouseMoved',...workspacePoint});await delay(100)
  check(await evaluate('document.querySelector(".app-scroll").clientWidth')===workspaceWidth,'workspace width stays fixed when pointer enters scroll region')
  check(await evaluate('getComputedStyle(document.querySelector(".app-scroll"),"::-webkit-scrollbar").width==="6px"&&getComputedStyle(document.querySelector(".app-scroll")).scrollbarColor==="auto"'),'hover preserves custom scrollbar instead of switching to native width')

  await go('/profile'); await clickText('Cập nhật thông tin'); await modal('profile edit mobile')
  await clickText('Đổi mật khẩu'); await modal('password mobile')
  await go('/households/11'); await clickText('Sửa thông tin hộ'); await modal('household edit mobile')
  await clickText('Đổi chủ hộ'); await modal('change head mobile')
  await clickText('Thêm thành viên'); await modal('resident editor mobile')
  await clickText('Xác nhận cả hộ chuyển đi'); await modal('household move out mobile')
  await go('/users'); await clickText('Cấp tài khoản'); await modal('user editor mobile')
  await go('/dev/ui'); await clickText('Mở hộp xác nhận'); await modal('confirmation mobile')
  role='RESIDENT'; await go('/my-household'); await clickText('Thêm thành viên'); await modal('resident add member mobile')
  await go('/my-requests'); await clickText('Chi tiết'); await modal('resident request detail mobile')
  role='ADMIN'; await size(720,450); await go('/households/11'); await clickText('Thêm thành viên'); await screenshot('layout-modal-short-viewport'); await modal('resident editor short viewport')
  await size(1440,900); await go('/apartments'); await evaluate("document.querySelector('.ui-row-actions button').click()"); await modal('apartment editor desktop')
  await size(390,844); await go('/households/11'); await evaluate("[...document.querySelectorAll('button')].find(n=>n.getClientRects().length&&n.textContent.includes('Lịch sử')).click()"); await until("[...document.querySelectorAll('dialog[open] button')].some(n=>n.textContent==='Xem đối chiếu')")
  await evaluate("[...document.querySelectorAll('dialog[open] button')].find(n=>n.textContent==='Xem đối chiếu').click()")
  await until("document.querySelectorAll('dialog[open]').length===2")
  check(await evaluate("getComputedStyle(document.querySelector('dialog[open] .ui-modal-body')).overflowY==='hidden' && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='hidden'"), 'nested dialog locks both parent dialog and workspace')
  await evaluate("[...document.querySelectorAll('dialog[open]')].at(-1).querySelector('.ui-modal-heading button').click()")
  await until("document.querySelectorAll('dialog[open]').length===1")
  check(await evaluate("getComputedStyle(document.querySelector('dialog[open] .ui-modal-body')).overflowY==='auto' && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='hidden'"), 'closing nested dialog preserves outer dialog lock')
  await modal('resident history mobile')
  await evaluate("[...document.querySelectorAll('button')].find(n=>n.getAttribute('aria-label')?.startsWith('Ghi nhận rời hộ')&&!n.disabled).click()")
  await modal('individual resident move out mobile')
  await go('/profile'); await clickText('Cập nhật thông tin')
  await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  await until("!document.querySelector('dialog[open]')")
  check(await evaluate("document.activeElement.textContent==='Cập nhật thông tin' && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='auto'"), 'Escape closes dialog and restores focus and scrolling')
  guest=true
  for (const [w,h] of [[1440,900],[390,844],[320,568],[720,450]]) { await size(w,h); for (const path of ['/','/login']) { await go(path); await metrics(`guest ${w}x${h} ${path}`) } }
  check(errors.length===0,'No uncaught browser errors',errors)
  check(writes.every(path=>path==='/api/household-intake/validate'),'No business mutation API was called',writes)
  console.log('PASS ' + results.length + ' layout assertions')
  }
} catch (error) { console.error('FAIL',await evaluate('location.pathname'),error.message,errors.slice(-3)); process.exitCode=1 }
finally { await fs.mkdir('.local',{recursive:true}); await fs.writeFile(process.env.LIST_GROUP ? '.local/'+process.env.LIST_GROUP+'-list-results.json' : process.env.HOUSEHOLDS_ONLY === '1' ? '.local/households-results.json' : process.env.SELECTS_ONLY === '1' ? '.local/selects-results.json' : process.env.APARTMENT_FORM_ONLY === '1' ? '.local/apartment-form-results.json' : process.env.APARTMENT_DETAIL_ONLY === '1' ? '.local/apartment-detail-results.json' : process.env.APARTMENTS_ONLY === '1' ? '.local/apartments-results.json' : process.env.DASHBOARD_ONLY === '1' ? '.local/dashboard-results.json' : process.env.LAYOUT_DETAILS_ONLY === '1' ? '.local/layout-results-details.json' : '.local/layout-results.json',JSON.stringify({results,errors,writes},null,2)); ws.close() }
