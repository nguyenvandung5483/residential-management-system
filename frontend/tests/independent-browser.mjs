// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.INDEPENDENT_UI_URL || 'http://127.0.0.1:5179'
const schema = process.env.INDEPENDENT_UI_TEST_SCHEMA || ''
if (!/^bluemoon_independentui_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set INDEPENDENT_UI_TEST_SCHEMA to the dedicated empty period UI test schema; never run against application data')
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

const fixture=JSON.parse((await fs.readFile('.local/independent-ui-fixture.json','utf8')).replace(/^\uFEFF/,''));if(fixture.schema!==schema)throw new Error('Fixture/schema mismatch')
async function detail(id){await go('/fee-periods/'+id);await until('document.querySelector(".period-time-card dd")')}
async function saveTiming(due,end,reason='Điều chỉnh độc lập'){
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")');if(due)await fill('period-due-date',due);await fill('period-expected-end',end);await fill('period-timing-reason',reason);await click('Lưu thời gian');await until('!document.querySelector("dialog[open]")')
}
try {
  contextId=(await cmd('Target.createBrowserContext')).browserContextId;const target=await cmd('Target.createTarget',{url:'about:blank',browserContextId:contextId});sessionId=(await cmd('Target.attachToTarget',{targetId:target.targetId,flatten:true})).sessionId
  await cmd('Page.enable');await cmd('Runtime.enable');await cmd('Network.enable');await cmd('Emulation.setFocusEmulationEnabled',{enabled:true});await cmd('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
  await go('/login');await login('period_admin');await until('document.querySelectorAll(".ui-table tbody tr").length===2')
  check(await evaluate('JSON.stringify([...document.querySelectorAll(".sidebar-section")].map(n=>n.textContent))===JSON.stringify(["TỔNG QUAN","QUẢN LÝ CƯ DÂN","QUẢN LÝ THU PHÍ","TÀI KHOẢN & HỆ THỐNG"])'),'four sidebar groups in required order')
  check(await evaluate('!document.querySelector(".sidebar-link[href*=billing-settings]")'),'settings menu removed')
  check(await evaluate('document.querySelectorAll(".ui-table thead th").length===7&&document.querySelector(".ui-table thead").textContent.includes("Hạn thanh toán")'),'list keeps seven columns with payment deadline')
  check((await api('/billing-settings')).status===404,'settings API removed')
  check((await api('/fee-periods/9001/schedule')).status===404,'schedule API removed')
  await click('Tạo đợt thu');await until('document.getElementById("period-name")');await fill('period-year','2052');await select('period-month','3');await fill('period-name','Đợt độc lập tháng ba')
  await click('Tạo đợt thu');await until('document.getElementById("period-dueDate").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods')).data.totalElements===2,'creation requires explicit dates')
  await fill('period-dueDate','2052-04-05');await fill('period-expectedEndDate','2052-04-04');await click('Tạo đợt thu');await until('document.getElementById("period-expectedEndDate").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods')).data.totalElements===2,'invalid date order creates nothing')
  await fill('period-expectedEndDate','2052-04-10');await fill('period-description','Mô tả gọn trong tiêu đề');await click('Tạo đợt thu');await until('document.querySelector(".period-time-card dd")')
  const id=await evaluate('location.pathname.split("/").at(-1)');let record=(await api('/fee-periods/'+id)).data
  check(record.period.dueDate==='2052-04-05'&&record.period.expectedEndDate==='2052-04-10','explicit independent dates persist across accounting month')
  check(record.period.pricingLockedAt===null&&record.period.collectionStartedAt===null,'creation does not start collection')
  check(await evaluate('document.querySelectorAll(".period-detail-page > section.panel").length===2'),'detail contains exactly two cards')
  check(await evaluate('document.querySelector(".period-detail-heading").textContent.includes("Mô tả gọn trong tiêu đề")&&!document.body.textContent.includes("Thông tin chung")'),'metadata integrated into header without general-info card')
  check(await evaluate('!["Tính thử tiền phí","Chốt lịch thu","Ngày bắt đầu thu dự kiến","Bắt đầu nhắc phí","Thời gian chờ sau hạn","Bắt đầu đến thu"].some(s=>document.body.textContent.includes(s))'),'retired concepts absent from detail')
  check(await evaluate('document.querySelector(".ui-table thead").textContent.includes("Mã khoản phí")===false'),'fee code column removed')
  const originalPath=await evaluate('location.pathname');await click('Chỉnh sửa');await until('document.getElementById("period-name")');check(await evaluate('location.pathname==='+JSON.stringify(originalPath)),'detail edit opens modal in place')
  check(await evaluate('!document.getElementById("period-dueDate")'),'metadata editor separated from timing');await fill('period-name','Đợt đổi tên tại chỗ');await click('Lưu đợt thu');await until('document.querySelector("h1")?.textContent==="Đợt đổi tên tại chỗ"')
  await saveTiming('2052-04-06','2052-04-12');await until('document.querySelector("[data-testid=period-expected-end]")?.textContent==="12/04/2052"')
  let timing=(await api('/fee-periods/'+id+'/timing')).data;check(timing.dueDate==='2052-04-06'&&timing.expectedEndDate==='2052-04-12','pending period edits both dates without finalizing schedule')
  await click('Lịch sử điều chỉnh');await until('document.querySelector("dialog[open] .ui-table tbody").textContent.includes("Điều chỉnh độc lập")')
  check(await evaluate('!document.querySelector(".period-time-card details")&&document.querySelector("dialog[open]").textContent.includes("05/04/2052")'),'history is modal and shows previous due date')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("06/04/2052")'),'history shows new due date')
  await click('Đóng hộp thoại')
  for(const [fee,price] of [['1001','7.000'],['1002','5.000']]){await click('Bổ sung khoản phí');await until('document.getElementById("period-fee")');await select('period-fee',fee);await fill('period-price',price);await click('Lưu đơn giá');await until('!document.querySelector("dialog[open]")')}
  await until('document.querySelectorAll(".ui-table tbody button").length===4');check(await evaluate('document.querySelectorAll(".ui-table thead th").length===3'),'pending fees show name, rate and actions only')
  check(await evaluate('document.querySelector(".ui-table").textContent.includes("7.000")&&document.querySelector(".ui-table").textContent.includes("đ/m²")'),'rates include units')
  record=(await api('/fee-periods/'+id)).data;const prices=JSON.stringify(record.items)
  await go('/fee-periods?q='+encodeURIComponent('Đợt đổi tên')+'&page=0&size=10');await until('document.querySelector(".ui-table tbody").textContent.includes("Đợt đổi tên")')
  const listPath=await evaluate('location.pathname+location.search');await click('Chỉnh sửa');await until('document.getElementById("period-name")');check(await evaluate('location.pathname+location.search==='+JSON.stringify(listPath)),'list edit opens in place preserving filters/page')
  await fill('period-description','Mô tả sau sửa danh sách');await click('Lưu đợt thu');await until('!document.querySelector("dialog[open]")');check(await evaluate('location.pathname+location.search==='+JSON.stringify(listPath)),'list save preserves URL state')
  await detail('9001');check(await evaluate('document.querySelectorAll(".ui-table thead th").length===2&&document.querySelectorAll(".ui-table tbody button").length===0'),'active fees hide entire action column')
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-due-date")');check(await evaluate('document.getElementById("period-due-date").readOnly'),'active payment deadline read-only')
  await fill('period-expected-end','2040-02-01');await fill('period-timing-reason','Gia hạn kết thúc');await click('Lưu thời gian');await until('!document.querySelector("dialog[open]")')
  check((await api('/fee-periods/9001/timing')).data.expectedEndDate==='2040-02-01','active end independently editable')
  check((await api('/fee-periods/9001/timing','PUT',{expectedRevision:'1',dueDate:'2040-01-21',expectedEndDate:'2040-02-02'})).status===409,'backend rejects active deadline change')
  await detail('9002');check(await evaluate('document.querySelectorAll(".ui-table thead th").length===2&&![...document.querySelectorAll("button")].some(n=>n.getClientRects().length&&["Chỉnh sửa","Chỉnh sửa thời gian","Kết thúc đợt thu"].includes(n.textContent.trim()))'),'ended period has no editing controls')
  check((await api('/fee-periods/9002/timing','PUT',{expectedRevision:'0',dueDate:'2040-02-20',expectedEndDate:'2040-02-28'})).status===409,'ended timing immutable')
  check(JSON.stringify((await api('/fee-periods/'+id)).data.items)===prices,'timing and metadata changes preserve fee values')
  for(let i=1;i<=10;i++)check((await api('/fee-periods','POST',{year:2030,month:i,name:'Đợt phân trang '+i,dueDate:'2030-'+String(i).padStart(2,'0')+'-20',expectedEndDate:'2030-'+String(i).padStart(2,'0')+'-28'})).status===201,'explicit dates pagination fixture '+i)
  await go('/fee-periods?size=10');await until('document.querySelectorAll(".ui-table tbody tr").length===10');await click('Trang sau');await until('document.querySelector(".ui-pagination")?.textContent.includes("Trang 2")&&document.querySelectorAll(".ui-table tbody tr").length===3');check(true,'real pagination preserved')
  for(const width of [1440,1024,768,390]){
    await cmd('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:false});await detail(id);check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'detail responsive '+width);await screenshot('independent-detail-'+width)
    await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")');check(await evaluate('document.querySelector("dialog[open]").getBoundingClientRect().width<=innerWidth'),'timing modal fits '+width);await screenshot('independent-editor-'+width);await click('Hủy');await go('/fee-periods');await screenshot('independent-list-'+width)
  }
  await cmd('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false});await go('/fee-periods');await click('Thu gọn thanh điều hướng');await until('document.querySelector(".sidebar-collapse").getAttribute("aria-expanded")==="false"');check(true,'sidebar collapse preserved');await click('Mở rộng thanh điều hướng')
  await login('period_staff');await detail(id);await saveTiming('2052-04-07','2052-04-13','STAFF chỉnh thời gian');check((await api('/fee-periods/'+id+'/timing')).data.dueDate==='2052-04-07','STAFF retains timing permission')
  await login('period_resident');await go('/dashboard');check(await evaluate('![...document.querySelectorAll(".sidebar-link")].some(n=>["/fee-types","/users"].includes(n.getAttribute("href")))'),'RESIDENT sidebar permissions preserved')
  check(await evaluate('["/my-household","/my-requests"].every(path=>[...document.querySelectorAll(".sidebar-link")].some(n=>n.getAttribute("href")===path))'),'RESIDENT household/request links preserved')
  check((await api('/fee-periods/'+id+'/timing')).status===403,'RESIDENT timing denied');check((await api('/fee-periods/'+id+'/timing/history')).status===403,'RESIDENT history denied')
  check(writes.every(w=>!w.path.endsWith('/start')&&!w.path.includes('/schedule')&&!w.path.includes('/lock-pricing')),'no fake start or retired schedule writes');check(errors.length===0,'no uncaught browser errors')
  console.log('PASS '+results.length+' independent-date UI/API assertions')
}catch(error){console.error('FAIL',error.message);process.exitCode=1;if(sessionId)await screenshot('independent-failure').catch(()=>{})}
finally{await fs.writeFile('.local/independent-ui-results.json',JSON.stringify({schema,results,errors,writes},null,2));if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId});ws.close()}

