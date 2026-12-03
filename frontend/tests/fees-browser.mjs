// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.FEE_UI_URL || 'http://127.0.0.1:5175'
const schema = process.env.FEE_UI_TEST_SCHEMA || ''
if (!/^bluemoon_fee9b_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set FEE_UI_TEST_SCHEMA to the dedicated empty fee9b test schema; never run against application data')
}
const version = await (await fetch(process.env.BLUEMOON_BROWSER_DEBUG_URL || 'http://127.0.0.1:9334/json/version')).json()
const ws = new WebSocket(version.webSocketDebuggerUrl)
await new Promise(resolve => ws.addEventListener('open', resolve, { once: true }))
let sequence = 0, sessionId, contextId, fault = '', delayed = false
const pending = new Map(), results = [], errors = [], writes = [], reads = []
function cmd(method, params = {}) {
  const id = ++sequence
  return new Promise((resolve, reject) => {
    pending.set(id, { resolve, reject })
    ws.send(JSON.stringify({ id, method, params, ...(!method.startsWith('Target.') && sessionId ? { sessionId } : {}) }))
  })
}
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
ws.addEventListener('message', async event => {
  const message = JSON.parse(event.data)
  if (message.id) {
    const callback = pending.get(message.id); pending.delete(message.id)
    if (message.error) callback?.reject(new Error(JSON.stringify(message.error))); else callback?.resolve(message.result)
    return
  }
  if (message.method === 'Runtime.exceptionThrown') errors.push(message.params.exceptionDetails.text)
  if (message.method === 'Network.requestWillBeSent') {
    const request = message.params.request
    if (new URL(request.url).pathname.startsWith('/api/fee-types')) {
      if (request.method === 'GET') reads.push(request.url)
      else writes.push({ method: request.method, path: new URL(request.url).pathname, body: request.postData ? JSON.parse(request.postData) : null })
    }
  }
  if (message.method === 'Fetch.requestPaused') {
    const { requestId, request } = message.params
    const mode = fault
    if (mode === 'delay') { delayed = true; await delay(900) }
    try {
      await cmd(mode === 'fail' ? 'Fetch.failRequest' : 'Fetch.continueRequest', mode === 'fail' ? { requestId, errorReason: 'Failed' } : { requestId })
    } catch (error) {
      if (!error.message.includes('Invalid InterceptionId')) errors.push(error.message)
    }
  }
})
async function evaluate(expression) {
  const response = await cmd('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
  if (response.exceptionDetails) throw new Error(response.exceptionDetails.exception?.description || response.exceptionDetails.text)
  return response.result.value
}
function check(condition, label) { if (!condition) throw new Error(label); results.push(label) }
async function until(expression) {
  for (let i = 0; i < 160; i++) { if (await evaluate(`Boolean(${expression})`)) return; await delay(50) }
  throw new Error('Timeout: ' + expression)
}
async function go(path) {
  await cmd('Page.navigate', { url: base + path })
  await until('document.readyState === "complete" && (document.querySelector("h1") || document.querySelector(".login-card"))')
  await until('!document.querySelector(".ui-spinner")'); await delay(150)
}
async function click(label) {
  await evaluate(`(() => { const scope=document.querySelector('dialog[open]')||document;const button=[...scope.querySelectorAll('button')].find(n=>n.getClientRects().length && (n.getAttribute('aria-label')===${JSON.stringify(label)} || n.textContent.trim()===${JSON.stringify(label)})); if(!button)throw new Error('Missing button');button.click() })()`)
}
async function fill(id, value) {
  await evaluate(`(() => {const n=document.getElementById(${JSON.stringify(id)});Object.getOwnPropertyDescriptor(n instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype,'value').set.call(n,${JSON.stringify(value)});n.dispatchEvent(new Event('input',{bubbles:true}));})()`)
}
async function select(id, value) {
  await evaluate(`document.getElementById(${JSON.stringify(id)}).click()`)
  await until('document.querySelector(".ui-dropdown-menu")')
  await evaluate(`(() => {const o=document.querySelector('[role="option"][data-value="'+${JSON.stringify(value)}+'"]');if(o){o.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}));o.click();return}throw new Error('Missing option')})()`)
}
async function api(path, method = 'GET', body) {
  return evaluate(`(async()=>{const method=${JSON.stringify(method)},headers={'Content-Type':'application/json'};if(method!=='GET'){const t=await(await fetch('/api/auth/csrf')).json();headers[t.headerName]=t.token}const r=await fetch('/api'+${JSON.stringify(path)},{method,headers,credentials:'include',${body === undefined ? '' : 'body:JSON.stringify(' + JSON.stringify(body) + '),'}});return {status:r.status,data:await r.json().catch(()=>null)}})()`)
}
async function login(username) {
  const response = await api('/auth/login', 'POST', { username, password: 'Fee-UI-Test-2026' })
  check(response.status === 200, username + ' real login')
  await go('/fee-types')
}
const row = code => `[...document.querySelectorAll('.ui-table tbody tr')].find(n=>n.querySelector('td')?.textContent===${JSON.stringify(code)})`
async function rowAction(code, label) {
  await evaluate(`${row(code)}.querySelector('button[aria-label="${label}"]').click()`)
}
async function submit() { await evaluate('document.getElementById("fee-form").requestSubmit()') }
async function screenshot(name) { await fs.writeFile('.local/' + name + '.png', Buffer.from((await cmd('Page.captureScreenshot', { format: 'png' })).data, 'base64')) }

try {
  contextId = (await cmd('Target.createBrowserContext')).browserContextId
  const target = await cmd('Target.createTarget', { url: 'about:blank', browserContextId: contextId })
  sessionId = (await cmd('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Network.enable')
  await cmd('Emulation.setFocusEmulationEnabled', { enabled: true })
  await cmd('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false })
  await go('/login'); await login('fee_admin')
  check((await api('/fee-types')).data.totalElements === 0, 'isolated real API starts empty')
  check(await evaluate('!!document.querySelector(".ui-page-state--empty")&&!document.querySelector(".ui-pagination")'), 'empty state hides pagination')
  check(await evaluate(`[...document.querySelectorAll('.sidebar-link')].some(n=>n.getAttribute('href')==='/fee-types')`), 'ADMIN sees menu')
  await click('Thêm khoản phí'); await until('document.getElementById("fee-form")')
  const before = writes.length
  await submit(); await until('document.getElementById("fee-name").getAttribute("aria-invalid")==="true"')
  check(writes.length === before, 'required fields block API writes')
  check(await evaluate('!document.querySelector("[name=unitPrice]")&&!document.querySelector("#fee-form").textContent.includes("Đơn giá")'), 'editor has no unit price')
  await select('fee-code', 'SERVICE'); await fill('fee-name', 'Phí dịch vụ'); await fill('fee-description', 'Theo diện tích căn hộ mỗi tháng')
  await submit(); await until('!document.querySelector("dialog[open]")&&document.querySelector(".ui-list-count")?.textContent.includes("1")')
  check((await api('/fee-types')).data.items[0].name === 'Phí dịch vụ', 'valid create persists through real API')
  check(await evaluate('document.querySelector(".ui-toast [role=status]")?.textContent.includes("Đã thêm")'), 'shared success Toast')
  await click('Thêm khoản phí'); await select('fee-code', 'SERVICE'); await fill('fee-name', 'Tên khác'); await submit()
  await until('document.getElementById("fee-code-error")')
  check((await api('/fee-types')).data.totalElements === 1, 'duplicate code rejected by backend without mutation')
  await select('fee-code', 'MANAGEMENT'); await fill('fee-name', 'Phí dịch vụ'); await submit()
  await until('document.getElementById("fee-name-error")')
  check((await api('/fee-types')).data.totalElements === 1, 'duplicate name rejected by backend without mutation')
  await fill('fee-name', 'Phí quản lý'); await submit(); await until('!document.querySelector("dialog[open]")&&document.querySelector(".ui-list-count")?.textContent.includes("2")')
  const fees = (await api('/fee-types')).data.items
  const service = fees.find(fee => fee.code === 'SERVICE'), management = fees.find(fee => fee.code === 'MANAGEMENT')
  check(fees.every(fee => fee.calculationMethod === 'BY_AREA' && !('unitPrice' in fee)), 'only two supported fee types with BY_AREA and no price')
  await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.getElementById("fee-name")')
  check(await evaluate('document.getElementById("fee-code").readOnly'), 'edit fixes original code')
  await fill('fee-name', 'Phí quản lý'); await submit(); await until('document.getElementById("fee-name-error")')
  check((await api('/fee-types/' + service.id)).data.name === 'Phí dịch vụ', 'duplicate edit preserves original')
  await fill('fee-name', 'Dịch vụ chung cư'); await fill('fee-description', ''); await submit(); await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-types/' + service.id)).data.description === null, 'valid edit clears optional description')
  await rowAction('SERVICE', 'Xem chi tiết'); await until('document.querySelector(".fee-detail")')
  check(await evaluate('document.querySelector(".fee-detail").textContent.includes("VNĐ/m²/tháng")'), 'detail reads real API and displays unit')
  await click('Đóng')
  await rowAction('SERVICE', 'Ngừng sử dụng'); await until('document.querySelector("dialog[open]")')
  check((await api('/fee-types/' + service.id)).data.active, 'opening confirmation does not mutate')
  await click('Hủy'); check((await api('/fee-types/' + service.id)).data.active, 'cancel does not mutate')
  await rowAction('SERVICE', 'Ngừng sử dụng'); await click('Ngừng sử dụng'); await until(`${row('SERVICE')}?.querySelector('.ui-badge')?.textContent==='Ngừng sử dụng'`)
  check(!(await api('/fee-types/' + service.id)).data.active, 'deactivation persists')
  await select('fees-active', 'false'); await until('document.querySelector(".ui-list-count")?.textContent.includes("1")')
  check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("SERVICE")'), 'status filter uses real API')
  await rowAction('SERVICE', 'Kích hoạt lại'); await click('Kích hoạt lại'); await until('!!document.querySelector(".ui-page-state--empty")')
  check((await api('/fee-types/' + service.id)).data.active, 'reactivation removes row from inactive filter')
  await click('Xóa bộ lọc'); await until('document.querySelector(".ui-list-count")?.textContent.includes("2")')
  await fill('fees-search', 'MANAGEMENT'); await click('Tìm kiếm'); await until('document.querySelector(".ui-list-count")?.textContent.includes("1")')
  check(reads.some(url => new URL(url).searchParams.get('q') === 'MANAGEMENT'), 'search reaches real API')
  await fill('fees-search', 'not-found'); await click('Tìm kiếm'); await until('document.querySelector(".ui-page-state--empty")')
  await click('Xóa bộ lọc'); await until('document.querySelector(".ui-list-count")?.textContent.includes("2")')
  await select('fees-size', '10'); await until('new URLSearchParams(location.search).get("size")==="10"&&!!document.querySelector(".ui-pagination")&&!document.querySelector(".ui-spinner")')
  await until(`document.querySelector('button[aria-label="Trang sau"]')?.disabled`)
  check(true, 'small catalogue has no fabricated next page')
  check((await api('/fee-types?size=1&page=1')).data.items.length === 1, 'real server pagination contract')
  await go('/fee-types?page=99'); await until('new URLSearchParams(location.search).get("page")==="0"&&!!document.querySelector(".ui-pagination")')
  check(true, 'out-of-range page recovers')
  // Real request is delayed/failed, never replaced with fabricated fee records.
  await cmd('Fetch.enable', { patterns: [{ urlPattern: base + '/api/fee-types*' }] })
  fault = 'delay'; await cmd('Page.navigate', { url: base + '/fee-types' }); await until('document.querySelector(".ui-table .ui-spinner")')
  check(await evaluate('!document.querySelector(".ui-pagination")'), 'loading hides stale pagination')
  await until('!!document.querySelector(".ui-pagination")'); fault = ''; check(delayed, 'loading check delayed actual API')
  fault = 'fail'; await go('/fee-types'); await until('document.querySelector(".ui-page-state--error")')
  check(await evaluate('!document.querySelector(".ui-pagination")'), 'network error state hides pagination')
  fault = ''; await click('Thử lại'); await until('!!document.querySelector(".ui-pagination")')
  check(true, 'retry restores real data')
  await rowAction('SERVICE', 'Ngừng sử dụng'); fault = 'fail'; await click('Ngừng sử dụng'); await until('document.querySelector("dialog[open] .login-error")')
  fault = ''; check((await api('/fee-types/' + service.id)).data.active, 'failed status write preserves active state')
  await click('Hủy'); await cmd('Fetch.disable')
  await login('fee_staff')
  await rowAction('MANAGEMENT', 'Chỉnh sửa'); await until('document.getElementById("fee-name")'); await fill('fee-name', 'Quản lý chung cư'); await submit(); await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-types/' + management.id)).data.name === 'Quản lý chung cư', 'STAFF edits real API')
  await rowAction('MANAGEMENT', 'Ngừng sử dụng'); await click('Ngừng sử dụng'); await until(`${row('MANAGEMENT')}?.querySelector('.ui-badge')?.textContent==='Ngừng sử dụng'`)
  await rowAction('MANAGEMENT', 'Kích hoạt lại'); await click('Kích hoạt lại'); await until(`${row('MANAGEMENT')}?.querySelector('.ui-badge')?.textContent==='Đang sử dụng'`)
  check((await api('/fee-types/' + management.id)).data.active, 'STAFF changes both statuses')
  for (const [width, height] of [[1920,1080],[1440,900],[1366,768],[768,1024],[390,844]]) {
    await cmd('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false }); await go('/fee-types')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1&&document.querySelector(".app-scroll").scrollWidth<=document.querySelector(".app-scroll").clientWidth+1'), 'no page overflow ' + width)
    check(await evaluate('[...document.querySelectorAll(".ui-row-actions button")].every(n=>n.getBoundingClientRect().width===36&&n.getBoundingClientRect().height===36&&!n.hasAttribute("title"))'), 'shared icon sizes and no native titles ' + width)
    await evaluate('document.querySelector(".ui-row-actions button").focus()'); await until('document.querySelector("[role=tooltip]")?.textContent==="Xem chi tiết"')
    check(await evaluate('document.querySelectorAll("[role=tooltip]").length===1'), 'single focus tooltip ' + width)
    await cmd('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape' }); await delay(150)
    if (width === 1440) {
      await evaluate('document.activeElement.blur()')
      const point = await evaluate(`(() => {const r=${row('SERVICE')}.querySelector('button[aria-label="Ngừng sử dụng"]').getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2}})()`)
      await cmd('Input.dispatchMouseEvent', { type: 'mouseMoved', ...point })
      await until('document.querySelector("[role=tooltip]")?.textContent==="Ngừng sử dụng"')
      check(await evaluate('getComputedStyle(document.querySelector("[role=tooltip]")).backgroundColor==="rgb(15, 23, 42)"&&document.querySelectorAll("[role=tooltip]").length===1'), 'hover shows only function name in shared dark tooltip')
      await cmd('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 1, y: 1 }); await delay(150)
    }
    await screenshot('fees-modern-' + width)
    await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.querySelector("dialog[open]")')
    check(await evaluate('(()=>{const r=document.querySelector("dialog[open]").getBoundingClientRect();return r.left>=0&&r.right<=innerWidth&&r.top>=0&&r.bottom<=innerHeight})()'), 'editor stays in viewport ' + width)
    await screenshot('fees-editor-' + width); await click('Hủy')
  }
  await login('fee_admin')
  for (const code of ['PARKING','WATER','ELECTRICITY','OTHER']) check((await api('/fee-types', 'POST', { code, name: 'Unsupported' })).status === 400, 'backend rejects ' + code)
  check((await api('/fee-types', 'POST', { code: 'SERVICE', name: 'Unsupported price', unitPrice: 100 })).status === 400, 'backend rejects price field')
  // Create a real resident through the existing atomic intake API, only in this test schema.
  const existingApartments = await api('/apartments?q=FEE-UI-101')
  const existingApartment = existingApartments.data.items.find(item => item.code === 'FEE-UI-101')
  const apartment = existingApartment ? { status: 200, data: existingApartment } : await api('/apartments', 'POST', { code: 'FEE-UI-101', floor: 1, area: '100.00' })
  check([200,201].includes(apartment.status), 'permission fixture apartment available in isolated schema')
  const residentAccounts = await api('/users?q=fee_resident')
  if (!residentAccounts.data.items.some(item => item.username === 'fee_resident')) {
    const intake = await api('/household-intake', 'POST', { apartmentId: apartment.data.id, moveInDate: '2026-01-01', representative: { fullName: 'Fee Permission Test', birthDate: '1990-01-01', gender: 'MALE', identityNumber: '099999999991', phone: null }, account: { username: 'fee_resident', password: 'Fee-UI-Test-2026', email: null }, members: [] })
    check(intake.status === 201, 'resident fixture created through real intake')
  } else check(true, 'resident permission fixture reused from isolated schema')
  await login('fee_resident')
  check(await evaluate(`!document.querySelector('.fees-list-page')&&![...document.querySelectorAll('.sidebar-link')].some(n=>n.getAttribute('href')==='/fee-types')`), 'RESIDENT has neither page nor menu')
  for (const [path, method, body] of [['/fee-types','GET'],['/fee-types/'+service.id,'GET'],['/fee-types','POST',{code:'SERVICE',name:'Forbidden'}],['/fee-types/'+service.id,'PUT',{name:'Forbidden'}],['/fee-types/'+service.id+'/status','PATCH',{active:false}]]) {
    check((await api(path,method,body)).status === 403, 'RESIDENT API forbidden ' + method + ' ' + path)
  }
  check(errors.length === 0, 'no uncaught browser exceptions')
  check(writes.filter(r=>r.method==='POST'&&!['PARKING','WATER','ELECTRICITY','OTHER'].includes(r.body?.code)).every(r=>!r.body?.unitPrice || r.body.name==='Unsupported price'), 'production form payloads contain no unit price')
  console.log('PASS ' + results.length + ' real API fee assertions')
} catch (error) {
  console.error('FAIL', error.message); process.exitCode = 1
  if (sessionId) await screenshot('fees-failure').catch(()=>{})
} finally {
  await fs.mkdir('.local', { recursive: true })
  await fs.writeFile('.local/fee9b-ui-results.json', JSON.stringify({ schema, results, errors, writes, reads }, null, 2))
  if (contextId) await cmd('Target.disposeBrowserContext', { browserContextId: contextId })
  ws.close()
}
