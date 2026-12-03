// Historical acceptance driver for V18-V20. Current V21 acceptance: completion-browser.mjs and completion-states-browser.mjs.
// Real API E2E. Start the backend on an isolated, empty *_test schema and Vite with its proxy.
// No response fixtures: only latency/network failures are injected for loading/error checks.
import fs from 'node:fs/promises'

const base = process.env.TIMING_UI_URL || 'http://127.0.0.1:5177'
const schema = process.env.TIMING_UI_TEST_SCHEMA || ''
if (!/^bluemoon_timingui_\d+_test$/.test(schema) || !['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) {
  throw new Error('Set TIMING_UI_TEST_SCHEMA to the dedicated empty period UI test schema; never run against application data')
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

const fixture = JSON.parse((await fs.readFile('.local/timing-ui-fixture.json','utf8')).replace(/^\uFEFF/,''))
if(fixture.schema!==schema)throw new Error('Fixture/schema mismatch')
const pendingId='1001', activeId='1002', closedId='1003'
async function detail(id) { await go('/fee-periods/'+id);await until('[...document.querySelectorAll("button")].some(n=>n.textContent.trim()==="Chỉnh sửa thời gian")') }
async function saveDate(date,reason='Điều chỉnh kế hoạch thu') {
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")')
  await fill('period-expected-end',date);await fill('period-timing-reason',reason);await click('Lưu thời gian')
  await until('!document.querySelector("dialog[open]")&&document.querySelector("[data-testid=period-expected-end]")?.textContent==='+JSON.stringify(date.split('-').reverse().join('/')))
}
try {
  contextId=(await cmd('Target.createBrowserContext')).browserContextId
  const target=await cmd('Target.createTarget',{url:'about:blank',browserContextId:contextId})
  sessionId=(await cmd('Target.attachToTarget',{targetId:target.targetId,flatten:true})).sessionId
  await cmd('Page.enable');await cmd('Runtime.enable');await cmd('Network.enable');await cmd('Emulation.setFocusEmulationEnabled',{enabled:true})
  await cmd('Emulation.setDeviceMetricsOverride',{width:1440,height:1100,deviceScaleFactor:1,mobile:false})
  await go('/login');await login('period_admin');await detail(pendingId)
  const settings=(await api('/billing-settings')).data
  const other=(await api('/fee-periods/'+closedId+'/timing')).data
  check(await evaluate('document.body.textContent.includes("Chưa bắt đầu")'),'before collection label')
  await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")')
  check(await evaluate('document.activeElement.id==="period-expected-end"'),'editor keyboard focus')
  check(await evaluate('document.querySelectorAll("#period-timing-form input").length===2'),'form only management end and reason')
  await click('Lưu thời gian');await until('document.getElementById("period-expected-end").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods/'+pendingId+'/timing/history')).data.totalElements===0,'empty date no mutation')
  await fill('period-expected-end','2026-12-31');await click('Lưu thời gian');await until('document.getElementById("period-expected-end").getAttribute("aria-invalid")==="true"')
  check((await api('/fee-periods/'+pendingId+'/timing')).data.revision==='0','invalid date no mutation')
  await fill('period-expected-end','2027-01-31');await click('Lưu thời gian');await until('!document.querySelector("dialog[open]")')
  const before=(await api('/fee-periods/'+pendingId+'/timing')).data
  check(before.expectedEndDate==='2027-01-31'&&before.actualStartedAt===null,'edit before start')
  await detail(activeId)
  check(await evaluate('document.body.textContent.includes("Đang thu phí")'),'active collection label from lifecycle fixture')
  const original=(await api('/fee-periods/'+activeId)).data
  const schedule=(await api('/fee-periods/'+activeId+'/schedule')).data
  const actual=(await api('/fee-periods/'+activeId+'/timing')).data.actualStartedAt
  await saveDate('2026-12-28')
  let timing=(await api('/fee-periods/'+activeId+'/timing')).data
  check(timing.expectedEndDate==='2026-12-28'&&timing.actualStartedAt===actual,'edit during collection preserves actual start')
  let history=(await api('/fee-periods/'+activeId+'/timing/history')).data
  check(history.totalElements===1&&history.items[0].previousEndDate==='2026-12-25'&&history.items[0].newEndDate==='2026-12-28'&&history.items[0].changedByName&&history.items[0].changedAt,'audit previous/new date, actor and timestamp')
  check(JSON.stringify((await api('/fee-periods/'+activeId+'/schedule')).data)===JSON.stringify(schedule),'deadline reminders and collection date unchanged')
  check(JSON.stringify((await api('/fee-periods/'+activeId)).data.items)===JSON.stringify(original.items),'prices unchanged after timing edit')
  check((await api('/fee-periods/'+activeId+'/items/1001','PUT',{unitPrice:'999.00'})).status===409,'active price remains locked')
  check((await api('/fee-periods/'+activeId+'/timing','PUT',{expectedRevision:'0',expectedEndDate:'2026-12-30'})).status===409,'stale revision API rejected')
  check((await api('/fee-periods/'+activeId+'/timing','PUT',{expectedRevision:timing.revision,expectedEndDate:'2026-12-30',dueDate:'2026-12-30'})).status===400,'deadline extension field rejected')
  await login('period_staff');await detail(activeId);await saveDate('2026-12-30','STAFF điều chỉnh thời gian')
  history=(await api('/fee-periods/'+activeId+'/timing/history')).data
  check(history.totalElements===2&&history.items[0].reason==='STAFF điều chỉnh thời gian','STAFF allowed with audit')
  check(JSON.stringify((await api('/fee-periods/'+closedId+'/timing')).data)===JSON.stringify(other),'other period unchanged')
  check(JSON.stringify((await api('/billing-settings')).data.current)===JSON.stringify(settings.current),'global settings unchanged')
  for(const width of [1440,768,390]) {
    await cmd('Emulation.setDeviceMetricsOverride',{width,height:1100,deviceScaleFactor:1,mobile:false})
    await detail(activeId);await evaluate('document.querySelector(".period-timing-history").open=true')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'),'no page overflow including audit table '+width)
    await evaluate('document.querySelector(".period-timing-details").scrollIntoView()');await screenshot('timing-detail-'+width)
    await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")')
    check(await evaluate('document.querySelector("dialog[open]").getBoundingClientRect().width<=innerWidth'),'editor fits '+width)
    await screenshot('timing-editor-'+width);await click('Hủy')
  }
  await detail(closedId);await click('Chỉnh sửa thời gian');await until('document.querySelector("dialog[open]")')
  check(await evaluate('document.querySelector("dialog[open]").textContent.includes("đã kết thúc")&&!document.getElementById("period-expected-end")'),'closed action explains block')
  await click('Đã hiểu')
  // Simulate another manager ending collection while the editor is open.
  await detail(activeId);await click('Chỉnh sửa thời gian');await until('document.getElementById("period-expected-end")');await fill('period-expected-end','2026-12-31')
  check((await api('/fee-periods/'+activeId+'/close','POST',{})).status===200,'explicit close only')
  await click('Lưu thời gian');await until('document.querySelector("dialog[open] [role=alert]")')
  check((await api('/fee-periods/'+activeId+'/timing/history')).data.totalElements===2,'stale open form cannot change closed period')
  await click('Hủy');await detail(activeId)
  check(await evaluate('document.body.textContent.includes("Đã kết thúc")'),'ended state UI')
  check((await api('/fee-periods/'+activeId+'/timing','PUT',{expectedRevision:'2',expectedEndDate:'2026-12-31'})).status===409,'closed API rejects timing edit')
  check(JSON.stringify((await api('/fee-periods/'+activeId)).data.items)===JSON.stringify(original.items),'closed period retains prices')
  await login('period_resident');await go('/fee-periods/'+activeId)
  check(await evaluate('!document.getElementById("period-timing-form")&&!document.querySelector(".period-timing-details")'),'RESIDENT no timing UI')
  for(const [path,method,body] of [['/fee-periods/'+activeId+'/timing','GET'],['/fee-periods/'+activeId+'/timing/history','GET'],['/fee-periods/'+activeId+'/timing','PUT',{expectedRevision:'2',expectedEndDate:'2026-12-31'}]]) check((await api(path,method,body)).status===403,'RESIDENT forbidden '+method+' '+path)
  check(errors.length===0,'no uncaught browser errors')
  console.log('PASS '+results.length+' real API timing assertions (start states seeded; no Phase 11 invoices)')
} catch(error) {
  console.error('FAIL',error.message);process.exitCode=1;if(sessionId)await screenshot('timing-failure').catch(()=>{})
} finally {
  await fs.writeFile('.local/timing-ui-results.json',JSON.stringify({schema,results,errors,writes},null,2))
  if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId});ws.close()
}

