// Historical acceptance driver for V18-V20. Current V21 acceptance: completion-browser.mjs and completion-states-browser.mjs.
// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.PERIOD_UI_URL || 'http://127.0.0.1:5176'
const schema = process.env.PERIOD_UI_TEST_SCHEMA || ''
if (!/^bluemoon_periodui_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set PERIOD_UI_TEST_SCHEMA to the dedicated empty period UI test schema; never run against application data')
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
    if (new URL(request.url).pathname.startsWith('/api/fee-periods')) {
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
  const response = await api('/auth/login', 'POST', { username, password: 'Period-UI-Test-2026' })
  check(response.status === 200, username + ' real login')
  await go('/fee-periods')
}
const row = code => `[...document.querySelectorAll('.ui-table tbody tr')].find(n=>n.querySelector('td')?.textContent===${JSON.stringify(code)})`
async function rowAction(code, label) {
  await evaluate(`${row(code)}.querySelector('button[aria-label="${label}"]').click()`)
}
async function submit() { await evaluate('document.getElementById("fee-form").requestSubmit()') }
async function screenshot(name) { await fs.writeFile('.local/' + name + '.png', Buffer.from((await cmd('Page.captureScreenshot', { format: 'png' })).data, 'base64')) }

const fixture = JSON.parse((await fs.readFile('.local/period-ui-fixture.json', 'utf8')).replace(/^\uFEFF/, ''))
if (fixture.schema !== schema) throw new Error('Fixture must match isolated period test schema')
async function submitPeriod() { await evaluate('document.getElementById("period-form").requestSubmit()') }
async function submitPrice() { await evaluate('document.getElementById("period-price-form").requestSubmit()') }

try {
  contextId = (await cmd('Target.createBrowserContext')).browserContextId
  const target = await cmd('Target.createTarget', { url: 'about:blank', browserContextId: contextId })
  sessionId = (await cmd('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Network.enable')
  await cmd('Emulation.setFocusEmulationEnabled', { enabled: true })
  await cmd('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false })
  await go('/login'); await login('period_admin')
  check((await api('/fee-periods')).data.totalElements === 1, 'isolated fixture has exactly one locked period')
  check(await evaluate(`[...document.querySelectorAll('.sidebar-link')].some(n=>n.getAttribute('href')==='/fee-periods')`), 'ADMIN sees period navigation')
  await click('Tạo kỳ thu'); await until('document.getElementById("period-form")')
  await fill('period-year', ''); const beforeInvalid = writes.length; await submitPeriod()
  await until('document.getElementById("period-year").getAttribute("aria-invalid")==="true"')
  check(writes.length === beforeInvalid, 'invalid calendar never writes')
  await fill('period-year', '2032'); await select('period-month', '1'); await submitPeriod()
  await until('!!document.querySelector(".period-summary")&&!document.querySelector("dialog[open]")')
  const id = await evaluate('location.pathname.split("/").at(-1)')
  check((await api('/fee-periods/' + id)).data.period.displayName === '01/2032', 'UI creates real period and navigates to detail')
  check(await evaluate('!!document.querySelector(".ui-page-state--empty")'), 'empty price table')
  await go('/fee-periods'); await click('Tạo kỳ thu'); await fill('period-year', '2032'); await select('period-month', '1'); await submitPeriod()
  await until('document.getElementById("period-month-error")')
  check((await api('/fee-periods')).data.totalElements === 2, 'duplicate period is rejected without extra data')
  await click('Hủy'); await go('/fee-periods/' + id)
  await click('Thêm đơn giá'); await until('document.getElementById("period-price")')
  check(reads.some(url => new URL(url).pathname === '/api/fee-periods/' + id), 'detail comes from real API')
  const beforePrice = writes.length
  await submitPrice(); await until('document.getElementById("period-price-error")')
  check(writes.length === beforePrice, 'required fee and price block writes')
  await select('period-fee', fixture.serviceId)
  for (const value of ['0', '-1', '1.234', '10000000000000', '1e3']) {
    await fill('period-price', value); await submitPrice(); await until('document.getElementById("period-price-error")')
  }
  check(writes.length === beforePrice, 'invalid/overflow/ambiguous prices never write')
  await fill('period-price', '9999999999999,99'); await submitPrice()
  await until('!document.querySelector("dialog[open]")&&!!document.querySelector(".period-summary")&&!document.querySelector(".ui-spinner")')
  check((await api('/fee-periods/' + id)).data.items[0].unitPrice === '9999999999999.99', 'maximum decimal remains exact through UI and backend')
  check(await evaluate('document.querySelector(".period-unit-price").textContent==="9.999.999.999.999,99"'), 'maximum price display never uses floating point')
  await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.getElementById("period-price")')
  await fill('period-price', '1234.50'); await submitPrice(); await until('!document.querySelector("dialog[open]")&&!document.querySelector(".ui-spinner")&&!!document.querySelector(".period-summary")')
  check((await api('/fee-periods/' + id)).data.items[0].unitPrice === '1234.50', 'editing real price persists')
  await click('Thêm đơn giá'); await until('document.getElementById("period-fee")'); await select('period-fee', fixture.managementId); await fill('period-price', '0,01'); await submitPrice()
  await until('!document.querySelector("dialog[open]")&&!!document.querySelector(".period-summary")&&!document.querySelector(".ui-spinner")')
  check((await api('/fee-periods/' + id)).data.items.length === 2, 'both v1 fee types configured once')
  await click('Thêm đơn giá'); await until('document.querySelector("dialog[open] .ui-page-state--empty")')
  check(await evaluate('![...document.querySelectorAll("dialog[open] button")].some(n=>n.textContent==="Lưu đơn giá")'), 'no available active fee offers no fake save')
  await click('Hủy')
  await click('Kết thúc đợt thu'); await until('document.querySelector("dialog[open]")')
  check((await api('/fee-periods/' + id)).data.period.status === 'OPEN', 'opening close confirmation does not mutate')
  await click('Hủy'); check((await api('/fee-periods/' + id)).data.period.status === 'OPEN', 'cancel close preserves state')
  await click('Kết thúc đợt thu'); await click('Kết thúc đợt thu'); await until('!document.querySelector("dialog[open]")&&document.querySelector(".period-summary")?.textContent.includes("Đã kết thúc")')
  check((await api('/fee-periods/' + id)).data.items.length === 2, 'closing preserves historical prices')
  const beforeBlocked = writes.length
  await click('Thêm đơn giá'); await until('document.querySelector("dialog[open]")')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("Kỳ thu đã đóng")&&!document.getElementById("period-price")'), 'closed add explains business block')
  await click('Đã hiểu'); await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.querySelector("dialog[open]")')
  check(writes.length === beforeBlocked, 'closed edit does not send a write')
  await click('Đã hiểu')
  await go('/fee-periods/' + fixture.lockedPeriodId)
  check(await evaluate('document.querySelector(".period-summary").textContent.includes("Chưa bắt đầu")&&document.querySelector(".period-summary").textContent.includes("Đã khóa")'), 'OPEN and price lock are independent visible states')
  await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.querySelector("dialog[open]")')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("Đơn giá kỳ thu đã bị khóa")&&!document.getElementById("period-price")'), 'locked edit explains without changing price')
  await click('Đã hiểu')
  check(await evaluate('![...document.querySelectorAll("button")].some(n=>/Mở khóa|Khóa đơn giá/.test(n.textContent))'), 'no manual lock or unlock feature')
  const racePeriod = await api('/fee-periods', 'POST', { year: 2032, month: 2 })
  await api('/fee-periods/' + racePeriod.data.id + '/items', 'POST', { feeTypeId: fixture.serviceId, unitPrice: '10.00' })
  await go('/fee-periods/' + racePeriod.data.id); await rowAction('SERVICE', 'Chỉnh sửa'); await until('document.getElementById("period-price")')
  await api('/fee-periods/' + racePeriod.data.id + '/close', 'POST', {})
  await fill('period-price', '99.00'); await submitPrice(); await until('document.querySelector("dialog[open] .login-error")')
  check((await api('/fee-periods/' + racePeriod.data.id)).data.items[0].unitPrice === '10.00', 'server rejects stale form after another request closed period')
  check(await evaluate('document.getElementById("period-price").value==="99.00"'), 'rejected draft is retained')
  await click('Hủy')
  for (const year of [2030,2031]) for (let month=1;month<=12;month++) check((await api('/fee-periods','POST',{year,month})).status===201,'seed valid calendar '+year+'-'+month)
  await go('/fee-periods?year=2031&size=10')
  await until('document.querySelectorAll(".ui-table tbody tr").length===10')
  await click('Trang sau'); await until('document.querySelectorAll(".ui-table tbody tr").length===2&&!document.querySelector(".ui-spinner")')
  check(reads.some(url=>new URL(url).searchParams.get('page')==='1'&&new URL(url).searchParams.get('size')==='10'), 'pagination calls server for a real second page')
  await evaluate('document.querySelector(".ui-row-actions a").click()'); await until('!!document.querySelector(".period-summary")')
  check(await evaluate('document.querySelector(".apartment-back-link").getAttribute("href").includes("year=2031")&&document.querySelector(".apartment-back-link").getAttribute("href").includes("page=1")'), 'detail back link preserves filters and page')
  await go('/fee-periods'); await fill('periods-search','2020-01'); await click('Tìm kiếm'); await until('document.querySelector(".ui-list-count")?.textContent.includes("1")')
  check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("01/2020")'), 'calendar search uses real results')
  await click('Xóa bộ lọc'); await until('!location.search&&!document.querySelector(".ui-spinner")&&!!document.querySelector(".ui-pagination")')
  await select('periods-status','CLOSED'); await until('document.querySelectorAll(".ui-table tbody tr").length===2&&!document.querySelector(".ui-spinner")')
  check(await evaluate('[...document.querySelectorAll(".ui-table tbody tr")].every(n=>n.querySelector(".ui-badge").textContent==="Đã kết thúc")'), 'closed status filter')
  await fill('periods-search','not-found'); await click('Tìm kiếm'); await until('document.querySelector(".ui-page-state--empty")')
  check(await evaluate('!document.querySelector(".ui-pagination")'), 'empty hides pagination')
  await cmd('Fetch.enable',{patterns:[{urlPattern:base+'/api/fee-periods*'}]})
  fault='delay'; await cmd('Page.navigate',{url:base+'/fee-periods'}); await until('document.querySelector(".ui-table .ui-spinner")')
  check(await evaluate('!document.querySelector(".ui-pagination")'),'loading hides stale pagination')
  await until('!!document.querySelector(".ui-pagination")'); fault=''
  fault='fail'; await go('/fee-periods'); await until('document.querySelector(".ui-page-state--error")'); fault=''
  await click('Thử lại'); await until('!!document.querySelector(".ui-pagination")'); check(true,'real request retry restores list')
  await cmd('Fetch.disable')
  await login('period_staff'); const staffPeriod = await api('/fee-periods','POST',{year:2033,month:1})
  await go('/fee-periods/'+staffPeriod.data.id); await click('Thêm đơn giá'); await until('document.getElementById("period-fee")'); await select('period-fee',fixture.serviceId); await fill('period-price','25,25'); await submitPrice()
  await until('!document.querySelector("dialog[open]")&&!!document.querySelector(".period-summary")&&!document.querySelector(".ui-spinner")')
  check((await api('/fee-periods/'+staffPeriod.data.id)).data.items[0].unitPrice==='25.25','STAFF configures price through UI')
  for (const [width,height] of [[1920,1080],[1440,900],[1366,768],[768,1024],[390,844]]) {
    await cmd('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false}); await go('/fee-periods')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1&&document.querySelector(".app-scroll").scrollWidth<=document.querySelector(".app-scroll").clientWidth+1'),'list no page overflow '+width)
    await screenshot('periods-list-'+width)
    await go('/fee-periods/'+staffPeriod.data.id)
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1&&document.querySelector(".app-scroll").scrollWidth<=document.querySelector(".app-scroll").clientWidth+1'),'detail no page overflow '+width)
    await evaluate('document.querySelector(".ui-row-actions button[aria-label]").focus()')
    await until('document.querySelector("[role=tooltip]")?.textContent==="Chỉnh sửa"')
    check(await evaluate('document.querySelectorAll("[role=tooltip]").length===1&&![...document.querySelectorAll(".ui-row-actions button")].some(n=>n.hasAttribute("title"))'),'single shared tooltip '+width)
    await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape'}); await delay(150)
    await screenshot('periods-detail-'+width)
    await rowAction('SERVICE','Chỉnh sửa'); await until('document.getElementById("period-price")')
    check(await evaluate('(()=>{const r=document.querySelector("dialog[open]").getBoundingClientRect();return r.left>=0&&r.right<=innerWidth&&r.top>=0&&r.bottom<=innerHeight})()'),'price editor fits viewport '+width)
    await screenshot('periods-editor-'+width); await click('Hủy')
  }
  await login('period_admin'); await api('/fee-types/'+fixture.serviceId+'/status','PATCH',{active:false})
  await go('/fee-periods/'+staffPeriod.data.id); await rowAction('SERVICE','Chỉnh sửa'); await until('document.querySelector("dialog[open]")')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("Loại phí đã ngừng sử dụng")'),'inactive fee retains price and explains edit block')
  await click('Đã hiểu')
  const apartment = await api('/apartments','POST',{code:'PERIOD-UI-101',floor:1,area:'100.00'})
  const intake = await api('/household-intake','POST',{apartmentId:apartment.data.id,moveInDate:'2026-01-01',representative:{fullName:'Period Permission Test',birthDate:'1990-01-01',gender:'MALE',identityNumber:'099999999992',phone:null},account:{username:'period_resident',password:'Period-UI-Test-2026',email:null},members:[]})
  check(intake.status===201,'real resident permission fixture')
  await login('period_resident')
  check(await evaluate('!document.querySelector(".periods-list-page")&&![...document.querySelectorAll(".sidebar-link")].some(n=>n.getAttribute("href")==="/fee-periods")'),'RESIDENT cannot see list/menu')
  await go('/fee-periods/'+id); check(await evaluate('!document.querySelector(".period-summary")'),'RESIDENT cannot access detail')
  for (const [path,method,body] of [['/fee-periods','GET'],['/fee-periods/'+id,'GET'],['/fee-periods','POST',{year:2034,month:1}],['/fee-periods/'+id+'/items','POST',{feeTypeId:fixture.serviceId,unitPrice:'1.00'}],['/fee-periods/'+id+'/items/'+fixture.serviceId,'PUT',{unitPrice:'2.00'}],['/fee-periods/'+id+'/close','POST',{}]]) check((await api(path,method,body)).status===403,'RESIDENT API forbidden '+method+' '+path)
  check(writes.filter(write=>write.body?.unitPrice!==undefined).every(write=>typeof write.body.unitPrice==='string'),'all price requests preserve decimal strings')
  check(errors.length===0,'no uncaught browser errors')
  console.log('PASS '+results.length+' real API period assertions')
} catch (error) {
  console.error('FAIL',error.message); process.exitCode=1
  if(sessionId)await screenshot('periods-failure').catch(()=>{})
} finally {
  await fs.mkdir('.local',{recursive:true})
  await fs.writeFile('.local/period-ui-results.json',JSON.stringify({schema,results,errors,writes,reads},null,2))
  if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId})
  ws.close()
}
