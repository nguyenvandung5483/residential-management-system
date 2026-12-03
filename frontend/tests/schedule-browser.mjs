// Historical acceptance driver for V18-V20. Current V21 acceptance: completion-browser.mjs and completion-states-browser.mjs.
// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.SCHEDULE_UI_URL || 'http://127.0.0.1:5176'
const schema = process.env.SCHEDULE_UI_TEST_SCHEMA || ''
if (!/^bluemoon_scheduleui_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set SCHEDULE_UI_TEST_SCHEMA to the dedicated empty period UI test schema; never run against application data')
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

const fixture = JSON.parse((await fs.readFile('.local/schedule-ui-fixture.json', 'utf8')).replace(/^\uFEFF/, ''))
if (fixture.schema !== schema) throw new Error('Fixture/schema mismatch')
try {
  contextId = (await cmd('Target.createBrowserContext')).browserContextId
  const target = await cmd('Target.createTarget', { url: 'about:blank', browserContextId: contextId })
  sessionId = (await cmd('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Network.enable')
  await cmd('Emulation.setFocusEmulationEnabled', { enabled: true })
  await cmd('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await go('/login'); await login('period_admin'); await go('/billing-settings')
  await until('document.getElementById("billing-issueDay")')
  check(await evaluate('document.querySelector("h1").textContent==="Cài đặt lịch thu"'), 'settings page title')
  check((await api('/billing-settings')).data.revision === '0', 'empty settings use no business defaults')
  await click('Lưu cài đặt'); await until('document.getElementById("billing-issueDay").getAttribute("aria-invalid")==="true"')
  check((await api('/billing-settings')).data.revision === '0', 'missing values do not write')
  await fill('billing-issueDay', '20'); await fill('billing-dueDay', '10'); await fill('billing-collectionWaitDays', '0'); await click('Lưu cài đặt')
  await until('document.getElementById("billing-dueDay").getAttribute("aria-invalid")==="true"')
  check((await api('/billing-settings')).data.revision === '0', 'invalid date order does not write')
  await fill('billing-issueDay', '1'); await fill('billing-dueDay', '20'); await fill('billing-collectionWaitDays', '2'); await click('Lưu cài đặt')
  await until('document.querySelector(".ui-toast")')
  const first = (await api('/billing-settings')).data
  check(first.current === null && first.next.issueDay === 1 && first.next.notificationChannel === 'IN_APP', 'real settings effective next month and channel')
  const period = await api('/fee-periods', 'POST', { year: first.nextEffectiveYear, month: first.nextEffectiveMonth })
  check(period.status === 201, 'real period for effective month')
  const id = period.data.id
  await go('/fee-periods/' + id); await until('[...document.querySelectorAll("button")].some(n=>n.textContent.trim()==="Chốt lịch thu")')
  const preview = (await api('/fee-periods/' + id + '/schedule')).data
  check(preview.preview.dueDate.endsWith('-20') && preview.preview.collectionFromDate.endsWith('-23'), 'real preview dates')
  await click('Chốt lịch thu'); await until('document.querySelector("dialog[open]")')
  check((await api('/fee-periods/' + id + '/schedule')).data.snapshot === null, 'confirmation does not mutate before confirm')
  await click('Chốt lịch thu'); await until('!document.querySelector("dialog[open]")&&document.body.textContent.includes("Đã chốt lịch")')
  const frozen = (await api('/fee-periods/' + id + '/schedule')).data.snapshot
  check(frozen.versionId === first.revision, 'finalization saves exact version')
  await go('/billing-settings'); await until('document.getElementById("billing-dueDay")'); await fill('billing-dueDay', '25'); await click('Lưu cài đặt'); await until('document.querySelector(".ui-toast")')
  const second = (await api('/billing-settings')).data
  check(second.revision !== first.revision, 'append new version')
  check(JSON.stringify((await api('/fee-periods/' + id + '/schedule')).data.snapshot) === JSON.stringify(frozen), 'settings changes preserve frozen schedule')
  check((await api('/billing-settings', 'PUT', { expectedRevision: first.revision, issueDay: 1, dueDay: 21, collectionWaitDays: 0 })).status === 409, 'stale settings rejected')
  for (const body of [{expectedRevision:second.revision,issueDay:0,dueDay:20,collectionWaitDays:0},{expectedRevision:second.revision,issueDay:20,dueDay:10,collectionWaitDays:0},{expectedRevision:second.revision,issueDay:1,dueDay:20,collectionWaitDays:-1},{expectedRevision:second.revision,issueDay:1,dueDay:20,collectionWaitDays:2147483647},{expectedRevision:second.revision,issueDay:1,dueDay:20,collectionWaitDays:0,unitPrice:'5.00'}]) check((await api('/billing-settings','PUT',body)).status===400, 'API rejects invalid/unsupported settings '+JSON.stringify(body))
  const laterYear = first.nextEffectiveMonth === 12 ? first.nextEffectiveYear + 1 : first.nextEffectiveYear
  const laterMonth = first.nextEffectiveMonth % 12 + 1
  const later = (await api('/fee-periods','POST',{year:laterYear,month:laterMonth})).data.id
  check((await api('/fee-periods/'+later+'/schedule')).data.preview.dueDate.endsWith('-25'),'unfinalized later period uses latest settings')
  check((await api('/fee-periods/'+later+'/schedule','POST',{expectedVersionId:first.revision})).status===409,'stale schedule preview rejected')
  await api('/fee-periods/'+later+'/close','POST',{})
  check((await api('/fee-periods/'+later+'/schedule','POST',{expectedVersionId:second.revision})).status===409,'closed period cannot finalize')
  await go('/fee-periods/'+later); await until('[...document.querySelectorAll("button")].some(n=>n.textContent.trim()==="Chốt lịch thu")')
  await click('Chốt lịch thu'); await until('document.querySelector("dialog[open]")')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("đóng")'),'closed schedule action explains business block')
  await click('Đã hiểu')
  fault='delay';delayed=false;await cmd('Fetch.enable',{patterns:[{urlPattern:'*/api/billing-settings',requestStage:'Request'}]})
  await cmd('Page.navigate',{url:base+'/billing-settings'})
  await until('document.body.textContent.includes("Đang tải cài đặt")')
  check(true,'settings loading state')
  await until('document.getElementById("billing-issueDay")');fault='fail'
  await go('/billing-settings');await until('document.body.textContent.includes("Không tải được cài đặt")')
  check(await evaluate('!document.getElementById("billing-issueDay")'),'settings network error preserves no editable stale form')
  fault='';await cmd('Fetch.disable');await go('/billing-settings');await until('document.getElementById("billing-issueDay")')
  for(const width of [1440,1024,768,390]) {
    await cmd('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:false})
    await go('/billing-settings'); await until('document.getElementById("billing-issueDay")')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'settings no page overflow '+width)
    await screenshot('schedule-settings-'+width)
    await go('/fee-periods/'+id); await until('document.body.textContent.includes("Đã chốt lịch")')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'period no page overflow '+width)
    await screenshot('schedule-period-'+width)
  }
  await login('period_staff'); await go('/billing-settings'); await until('document.getElementById("billing-issueDay")')
  check(await evaluate('document.getElementById("billing-issueDay").disabled&&!Array.from(document.querySelectorAll("button")).some(n=>n.textContent.trim()==="Lưu cài đặt")'),'STAFF read-only settings UI')
  check((await api('/billing-settings','PUT',{expectedRevision:second.revision,issueDay:1,dueDay:20,collectionWaitDays:0})).status===403,'STAFF settings write forbidden at API')
  check((await api('/billing-settings')).status===200,'STAFF settings read allowed')
  await login('period_resident'); await go('/billing-settings')
  check(await evaluate('!document.getElementById("billing-issueDay")&&![...document.querySelectorAll("a")].some(n=>n.getAttribute("href")==="/billing-settings")'),'RESIDENT cannot access settings UI/menu')
  for(const [path,method,body] of [['/billing-settings','GET'],['/billing-settings','PUT',{expectedRevision:second.revision,issueDay:1,dueDay:20,collectionWaitDays:0}],['/fee-periods/'+id+'/schedule','GET'],['/fee-periods/'+id+'/schedule','POST',{expectedVersionId:first.revision}]]) check((await api(path,method,body)).status===403,'RESIDENT forbidden '+method+' '+path)
  check(errors.length===0,'no uncaught browser errors')
  console.log('PASS '+results.length+' real API schedule assertions')
} catch(error) {
  console.error('FAIL',error.message);process.exitCode=1
  if(sessionId) await screenshot('schedule-failure').catch(()=>{})
} finally {
  await fs.writeFile('.local/schedule-ui-results.json',JSON.stringify({schema,results,errors},null,2))
  if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId})
  ws.close()
}

