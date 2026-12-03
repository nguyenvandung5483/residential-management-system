// Historical V21 acceptance driver. Current V22 acceptance: independent-browser.mjs.
// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.COMPLETION_UI_URL || 'http://127.0.0.1:5178'
const schema = process.env.COMPLETION_UI_TEST_SCHEMA || ''
if (!/^bluemoon_completionui_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set COMPLETION_UI_TEST_SCHEMA to the dedicated empty period UI test schema; never run against application data')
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
  for (let i = 0; i < 160; i++) { if (await evaluate(`(()=>{try{return Boolean(${expression})}catch{return false}})()`)) return; await delay(50) }
  throw new Error('Timeout: ' + expression)
}
async function go(path) {
  await cmd('Page.navigate', { url: base + path })
  await until('document.readyState === "complete" && (document.querySelector("h1") || document.querySelector(".login-card"))')
  await until('!document.querySelector(".ui-spinner")'); await delay(150)
}
async function click(label) {
  await until(`(()=>{const scope=document.querySelector('dialog[open]')||document;return [...scope.querySelectorAll('button')].some(n=>n.getClientRects().length&&(n.getAttribute('aria-label')===${JSON.stringify(label)}||n.textContent.trim()===${JSON.stringify(label)}))})()`)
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

const fixture=JSON.parse((await fs.readFile('.local/completion-ui-fixture.json','utf8')).replace(/^\uFEFF/,''))
if(fixture.schema!==schema)throw new Error('Fixture/schema mismatch')
async function detail(id) { await go('/fee-periods/'+id);await until('document.body.textContent.includes("Tính thử tiền phí")') }
async function addFee(fee,price) {
  await click('Bổ sung khoản phí');await until('document.getElementById("period-fee")');await select('period-fee',fee);await fill('period-price',price);await click('Lưu đơn giá');await until('!document.querySelector("dialog[open]")')
}
async function feeAction(code,label) { await until(`(()=>{const row=[...document.querySelectorAll('.ui-table tbody tr')].find(n=>[...n.querySelectorAll('td')].some(c=>c.textContent===${JSON.stringify(code)}));return row&&[...row.querySelectorAll('button')].some(n=>n.getAttribute('aria-label')===${JSON.stringify(label)})})()`);await evaluate(`(()=>{const row=[...document.querySelectorAll('.ui-table tbody tr')].find(n=>[...n.querySelectorAll('td')].some(c=>c.textContent===${JSON.stringify(code)}));row.querySelector('button[aria-label="${label}"]').click()})()`) }
try {
  contextId=(await cmd('Target.createBrowserContext')).browserContextId
  const target=await cmd('Target.createTarget',{url:'about:blank',browserContextId:contextId});sessionId=(await cmd('Target.attachToTarget',{targetId:target.targetId,flatten:true})).sessionId
  await cmd('Page.enable');await cmd('Runtime.enable');await cmd('Network.enable');await cmd('Emulation.setFocusEmulationEnabled',{enabled:true});await cmd('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
  await go('/login');await login('period_admin')
  check(await evaluate('document.querySelector("h1").textContent==="Đợt thu phí"'),'consistent page terminology')
  check(await evaluate('document.querySelectorAll(".ui-table thead th").length===7'),'exactly seven list columns')
  check(await evaluate('document.querySelectorAll(".ui-stat-card").length===4'),'four real statistic cards')
  check(await evaluate('new Set([...document.querySelectorAll(".ui-stat-card")].map(n=>Math.round(n.getBoundingClientRect().top))).size===1'),'desktop stat cards in one row')
  check(await evaluate('!![...document.querySelectorAll(".sidebar-link")].find(n=>n.getAttribute("href")==="/fee-periods")?.querySelector("svg.lucide-calendar-days")'),'CalendarDays navigation icon')
  const locked=(await api('/fee-periods/9001')).data
  check(locked.period.displayState==='COLLECTING'&&locked.period.collectionStartedAt===null,'legacy pricing lock maps collecting without invented actual start')
  const legacy=(await api('/fee-periods/9002')).data
  check(legacy.period.displayState==='ENDED'&&legacy.period.pricingLockedAt===null&&legacy.period.collectionStartedAt===null,'legacy closed without start preserved')
  await click('Tạo đợt thu');await until('document.getElementById("period-name")');await fill('period-year','2051');await select('period-month','1')
  check(await evaluate('document.getElementById("period-name").value==="Thu phí chung cư tháng 01/2051"'),'automatic name suggestion follows calendar')
  await fill('period-name','Đợt riêng được giữ');await select('period-month','2')
  check(await evaluate('document.getElementById("period-name").value==="Đợt riêng được giữ"'),'custom name never overwritten')
  await fill('period-name','');await click('Tạo đợt thu');await until('document.getElementById("period-name").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods')).data.totalElements===2,'blank name does not create period')
  await fill('period-name','Đợt kiểm tra riêng');await fill('period-description','Mô tả đợt thử');await click('Tạo đợt thu');await until('document.body.textContent.includes("Tính thử tiền phí")')
  const id=await evaluate('location.pathname.split("/").at(-1)')
  check(await evaluate('document.querySelector("h1").textContent==="Đợt kiểm tra riêng"'),'detail main title uses period name')
  check((await api('/fee-periods/'+id)).data.period.displayState==='NOT_STARTED','new period not started and unlocked')
  check(await evaluate('![...document.querySelectorAll("button")].some(n=>n.getClientRects().length&&n.textContent.trim()==="Kết thúc đợt thu")'),'no end operation for not-started period')
  check((await api('/fee-periods/'+id+'/close','POST',{})).status===409,'backend rejects closing not-started period')
  check((await api('/fee-periods','POST',{year:2051,month:2,name:'Trùng'})).status===409,'duplicate calendar rejected')
  for(const body of [{year:2052,month:1,name:''},{year:2052,month:1,name:'x'.repeat(151)},{year:2052,month:1,name:'Tên',description:'x'.repeat(501)},{year:2052,month:1}])check((await api('/fee-periods','POST',body)).status===400,'required/maximum metadata API validation')
  await addFee('1002','5.000');await until('document.querySelector(".ui-table").textContent.includes("MANAGEMENT")')
  check((await api('/fee-periods/'+id)).data.items[0].unitPrice==='5000.00','Vietnamese grouped input exact API decimal')
  check((await api('/fee-periods/'+id+'/items','POST',{feeTypeId:'1002',unitPrice:'5000.00'})).status===409,'duplicate fee rejected')
  for(const price of ['0','-1'])check((await api('/fee-periods/'+id+'/items','POST',{feeTypeId:'1001',unitPrice:price})).status===400,'nonpositive price rejected')
  await addFee('1001','7.000');await until('document.querySelector(".ui-table").textContent.includes("SERVICE")')
  const beforePreview=writes.length;await fill('period-estimate-area','80');await until('document.querySelector("[data-testid=period-estimate-total]")?.textContent==="960.000 đ"')
  check(writes.length===beforePreview,'calculator writes no financial data')
  check(await evaluate('!document.body.textContent.includes("Tổng đơn giá")'),'no summed unit-price display')
  await feeAction('SERVICE','Chỉnh sửa');await until('document.getElementById("period-price")');await fill('period-price','7.000,50');await click('Lưu đơn giá');await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-periods/'+id)).data.period.serviceUnitPrice==='7000.50','edit price exact cents')
  await feeAction('SERVICE','Loại bỏ khoản phí');await until('document.querySelector("dialog[open]")');await click('Loại bỏ khoản phí');await until('!document.querySelector("dialog[open]")')
  const removed=(await api('/fee-periods/'+id)).data
  check(removed.items.length===1&&removed.period.serviceFeeState==='NOT_APPLICABLE'&&removed.period.serviceUnitPrice===null,'explicit removal differs from missing configuration')
  check((await api('/fee-types')).data.totalElements===2,'removal preserves shared catalog')
  await go('/fee-periods');check(await evaluate('document.querySelector(".ui-table").textContent.includes("Không áp dụng")&&document.querySelector(".ui-table").textContent.includes("Chưa thiết lập")'),'list distinguishes not applicable and not configured')
  await detail(id);await addFee('1001','7.000');await until('document.querySelector(".ui-table").textContent.includes("SERVICE")')
  await click('Chỉnh sửa đợt thu');await until('document.getElementById("period-name")');await fill('period-name','Đợt đã chỉnh tên');await click('Lưu đợt thu');await until('document.querySelector("h1")?.textContent==="Đợt đã chỉnh tên"')
  await click('Chốt lịch thu');await until('document.querySelector("dialog[open]")');await click('Chốt lịch thu');await until('!document.querySelector("dialog[open]")&&document.body.textContent.includes("Đã chốt lịch")')
  const schedule=(await api('/fee-periods/'+id+'/schedule')).data
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")')
  check(await evaluate('document.querySelectorAll("#period-timing-form input").length===3'),'timing editor shows current/new date and reason')
  await fill('period-expected-end','2051-02-19');await click('Lưu thời gian');await until('document.getElementById("period-expected-end").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods/'+id+'/timing/history')).data.totalElements===0,'end before payment deadline blocked without audit')
  await fill('period-expected-end','2051-02-28');await fill('period-timing-reason','Điều chỉnh kế hoạch');await click('Lưu thời gian');await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-periods/'+id+'/timing')).data.expectedEndDate==='2051-02-28','management end updated')
  check(JSON.stringify((await api('/fee-periods/'+id+'/schedule')).data)===JSON.stringify(schedule),'timing edit preserves finalized payment snapshot')
  check((await api('/fee-periods/'+id+'/timing/history')).data.items[0].reason==='Điều chỉnh kế hoạch','timing audit with reason')
  for(let i=0;i<24;i++)check((await api('/fee-periods','POST',{year:2030+Math.floor(i/12),month:i%12+1,name:'Đợt phân trang '+i})).status===201,'real API pagination seed '+i)
  await go('/fee-periods');const stats=(await api('/fee-periods/statistics')).data
  check(stats.total===27&&stats.notStarted===25&&stats.collecting===1&&stats.ended===1,'global statistics span all pages and states')
  check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===20'),'real first page contains 20 rows')
  await click('Trang sau');await until('document.querySelector(".ui-pagination")?.textContent.includes("Trang 2")&&document.querySelectorAll(".ui-table tbody tr").length===7')
  check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===7'),'real second page')
  await go('/fee-periods');await select('periods-status','COLLECTING');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&document.querySelector(".ui-table tbody")?.textContent.includes("Legacy locked")')
  check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("Đang thu phí")'),'collecting filter')
  check(await evaluate('document.querySelectorAll(".ui-table tbody button").length===1&&!!document.querySelector(".ui-table tbody button svg.lucide-calendar-cog")'),'collecting actions eye link and CalendarCog only')
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")');await fill('period-expected-end','2040-01-31');await fill('period-timing-reason','Điều chỉnh mốc kết thúc');await click('Lưu thời gian');await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-periods/9001/timing')).data.expectedEndDate==='2040-01-31','CalendarCog edits active period from list')
  for(const [path,method,body] of [['/fee-periods/9001','PUT',{name:'Không được',description:null}],['/fee-periods/9001/items/1001','DELETE'],['/fee-periods/9001/items/1001','PUT',{unitPrice:'1.00'}]])check((await api(path,method,body)).status===409,'locked configuration forbidden '+method)
  await go('/fee-periods');await select('periods-status','ENDED');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&document.querySelector(".ui-table tbody")?.textContent.includes("Legacy closed")')
  check(await evaluate('document.querySelectorAll(".ui-table tbody button").length===0&&document.querySelectorAll(".ui-table tbody a").length===1'),'ended actions view only')
  check((await api('/fee-periods/9002/timing','PUT',{expectedRevision:'0',expectedEndDate:'2040-02-28'})).status===409,'closed timing backend forbidden')
  await go('/fee-periods');await fill('periods-search','đã chỉnh tên');await click('Tìm kiếm');await until('document.querySelectorAll(".ui-table tbody tr").length===1&&document.querySelector(".ui-table tbody")?.textContent.includes("Đợt đã chỉnh tên")')
  check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===1'),'search by custom name')
  await click('Xóa bộ lọc');await until('document.querySelectorAll(".ui-table tbody tr").length===20')
  for(const width of [1440,1024,768,390]) {
    await cmd('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:false});await go('/fee-periods')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'list responsive '+width);await screenshot('completion-list-'+width)
    await detail(id);check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'detail responsive '+width);await screenshot('completion-detail-'+width)
    await click('Chỉnh sửa đợt thu');await until('document.getElementById("period-name")');check(await evaluate('document.querySelector("dialog[open]").getBoundingClientRect().width<=innerWidth'),'editor responsive '+width);await screenshot('completion-editor-'+width);await click('Hủy')
  }
  await login('period_staff');await detail(id);await click('Chỉnh sửa đợt thu');await until('document.getElementById("period-name")');await fill('period-description','STAFF cập nhật');await click('Lưu đợt thu');await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-periods/'+id)).data.period.description==='STAFF cập nhật','STAFF authorized metadata edit')
  await go('/billing-settings');await until('document.getElementById("billing-issueDay")');check(await evaluate('document.getElementById("billing-issueDay").disabled'),'STAFF settings remains read-only')
  await login('period_resident');await go('/fee-periods');check(await evaluate('!document.querySelector(".periods-list-page")'),'RESIDENT cannot access page')
  for(const [path,method,body] of [['/fee-periods/statistics','GET'],['/fee-periods/'+id,'PUT',{name:'Không được'}],['/fee-periods/'+id+'/items/1001','DELETE'],['/fee-periods/'+id+'/timing','GET']])check((await api(path,method,body)).status===403,'RESIDENT forbidden '+method+' '+path)
  check(writes.every(w=>!w.path.includes('lock-pricing')&&!w.path.includes('start')),'no manual price lock or fake start endpoint')
  check(errors.length===0,'no uncaught browser errors');console.log('PASS '+results.length+' real API Phase 10 completion assertions')
} catch(error) { console.error('FAIL',error.message);process.exitCode=1;if(sessionId)await screenshot('completion-failure').catch(()=>{}) }
finally { await fs.writeFile('.local/completion-ui-results.json',JSON.stringify({schema,results,errors,writes},null,2));if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId});ws.close() }

