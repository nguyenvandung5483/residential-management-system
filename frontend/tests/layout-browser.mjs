// Run against a Vite server and a dedicated headless Chrome with --remote-debugging-port=9334.
// API traffic is fulfilled locally: these checks never write application data.
import fs from 'node:fs/promises'
const base = process.env.BLUEMOON_UI_URL || 'http://127.0.0.1:5173'
const tabs = await (await fetch('http://127.0.0.1:9334/json')).json()
const ws = new WebSocket(tabs.find(tab => tab.type === 'page').webSocketDebuggerUrl)
await new Promise(resolve => ws.addEventListener('open', resolve, { once: true }))
let seq = 0, role = 'ADMIN', guest = false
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
      if (url.pathname === '/api/household-intake/validate') { data = null; status = 204 }
      else { data = { message: 'Unexpected mutation blocked by layout fixture' }; status = 400 }
    }
    else if (url.pathname === '/api/health') data = { status: 'UP', application: 'BlueMoon API', database: 'MySQL' }
    else if (url.pathname === '/api/users/me') data = { ...users[0], role }
    else if (url.pathname === '/api/users') data = page(users)
    else if (url.pathname === '/api/apartments/statistics') data = { total: 20, occupied: 19, vacant: 1 }
    else if (url.pathname === '/api/apartments') data = page(apartments)
    else if (/^\/api\/apartments\/\d+$/.test(url.pathname)) data = apartments.find(a => a.id === url.pathname.split('/').at(-1))
    else if (url.pathname.endsWith('/residence-history')) data = [{ ...household, id: '11', headName: owner.fullName, current: true }]
    else if (url.pathname === '/api/households') data = page(Array.from({ length: 20 }, (_, i) => ({ ...household, id: String(i + 11) })))
    else if (url.pathname === '/api/households/me' || /^\/api\/households\/\d+$/.test(url.pathname)) data = household
    else if (url.pathname === '/api/household-intake/apartment-candidates') data = page([apartments[0]])
    else if (url.pathname.endsWith('/events')) data = events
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
async function clickText(text) { await evaluate(`(() => { const node = [...document.querySelectorAll('button')].find(n => n.getClientRects().length && n.textContent.trim() === ${JSON.stringify(text)}); if (!node) throw new Error('Missing button ' + ${JSON.stringify(text)}); node.click() })()`); await delay(80) }

async function fill(id, value) {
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
  const routes = { ADMIN: ['/dashboard','/profile','/users','/apartments','/apartments/1','/apartments/2','/households','/households/11','/residents','/residence-requests','/dev/ui','/403','/missing'], STAFF: ['/dashboard','/profile','/users','/apartments','/apartments/1','/apartments/2','/households','/households/11','/residents','/residence-requests','/403','/missing'], RESIDENT: ['/dashboard','/profile','/apartments','/apartments/2','/my-household','/my-requests','/403','/missing'] }
  if (process.env.LAYOUT_DETAILS_ONLY !== '1') for (const [name, paths] of Object.entries(routes)) {
    role=name
    for (const [w,h] of [[1440,900],[768,700],[390,844],[320,568],[720,450]]) {
      await size(w,h)
      for (const path of paths) { await go(path); await metrics(`${role} ${w}x${h} ${path}`) }
    }
  }
  role='ADMIN'; await size(1440,900); await go('/apartments/1'); await clickText('Tiếp nhận hộ gia đình'); await until('document.querySelector(".workspace-page .intake-page")')
  await metrics('intake desktop')
  check(await evaluate("getComputedStyle(document.querySelector('.app-scroll > .app-content:not(.workspace-page)')).display === 'none'"), 'intake replaces underlying detail instead of nesting a scrollport')
  await evaluate("document.querySelector('.sidebar-collapse').click()")
  await metrics('intake collapsed sidebar')
  await size(390,844); await metrics('intake mobile'); await clickText('Tiếp tục →')
  await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Chủ hộ")')
  await metrics('intake owner mobile')
  for (const [id,value] of Object.entries({ 'household-account-username':'layouthead', 'household-account-password':'Not-saved-2026', 'household-representative-fullName':'Nguyễn Văn An', 'household-representative-birthDate':'1985-05-01', 'household-representative-gender':'MALE', 'household-representative-identityNumber':'012345678901' })) await fill(id,value)
  await clickText('Tiếp tục →'); await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Thành viên")')
  for (let i=0;i<3;i++) {
    await clickText('+ Thêm thành viên')
    for (const [id,value] of Object.entries({ 'intake-member-fullName':'Thành viên ' + i, 'intake-member-birthDate':'2010-01-01', 'intake-member-gender':'FEMALE', 'intake-member-identityNumber':'01234567890' + (i+2) })) await fill(id,value)
    await clickText('Lưu thành viên')
  }
  await metrics('intake member table mobile')
  check(await evaluate("(() => {const t=document.querySelector('.intake-table');t.scrollLeft=100;return t.scrollLeft>0})()"), 'wide intake table scrolls horizontally in its own region')
  await clickText('Tiếp tục →'); await until('document.querySelector(".intake-steps [aria-current=step]")?.textContent.includes("Xác nhận")')
  await metrics('intake confirmation mobile'); await screenshot('layout-intake-mobile')
  await size(720,450); await metrics('intake confirmation 200-percent-equivalent viewport')
  await size(1440,900); await metrics('intake confirmation desktop'); await screenshot('layout-intake-desktop')
  await clickText('Hủy')
  await go('/apartments'); await size(390,844)
  check(await evaluate("(() => {const t=document.querySelector('.ui-table-region');t.scrollLeft=100;return t.scrollLeft>0})()"), 'wide data table scrolls horizontally inside its own region')
  await evaluate("document.getElementById('mobile-menu-toggle').click()")
  check(await evaluate("document.querySelector('.app-scroll').inert && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='hidden' && document.querySelector('.app-sidebar').getBoundingClientRect().bottom<=innerHeight+1"), 'mobile menu remains inside viewport and locks the workspace')
  await evaluate("document.querySelector('.mobile-menu-backdrop').click()")
  check(await evaluate("!document.querySelector('.app-scroll').inert && getComputedStyle(document.querySelector('.app-scroll')).overflowY==='auto'"), 'closing mobile menu restores workspace scrolling')
  await evaluate("document.querySelector('.app-scroll').scrollTop=500;document.querySelector('nav a[href=\"/profile\"]').click()")
  await until('document.querySelector(".profile-actions")')
  check(await evaluate("document.querySelector('.app-scroll').scrollTop===0"), 'client-side route changes reset main scroll position')
  check(await evaluate("getComputedStyle(document.querySelector('.app-scroll'),'::-webkit-scrollbar').width==='6px'"), 'shared Chromium scrollbar is 6px')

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
  await size(1440,900); await go('/apartments'); await evaluate("document.querySelector('button.apartment-icon-action').click()"); await modal('apartment editor desktop')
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
} catch (error) { console.error('FAIL',await evaluate('location.pathname'),error.message,errors.slice(-3)); process.exitCode=1 }
finally { await fs.mkdir('.local',{recursive:true}); await fs.writeFile(process.env.LAYOUT_DETAILS_ONLY === '1' ? '.local/layout-results-details.json' : '.local/layout-results.json',JSON.stringify({results,errors,writes},null,2)); ws.close() }
