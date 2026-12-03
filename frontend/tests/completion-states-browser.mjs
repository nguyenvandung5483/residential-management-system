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
if(fixture.schema!==schema)throw new Error('Fixture mismatch')
try {
  contextId=(await cmd('Target.createBrowserContext')).browserContextId;const target=await cmd('Target.createTarget',{url:'about:blank',browserContextId:contextId});sessionId=(await cmd('Target.attachToTarget',{targetId:target.targetId,flatten:true})).sessionId
  await cmd('Page.enable');await cmd('Runtime.enable');await cmd('Network.enable');await cmd('Emulation.setFocusEmulationEnabled',{enabled:true});await cmd('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
  await go('/login');await login('period_admin');await until('document.querySelectorAll(".ui-table tbody tr").length===20')
  check(await evaluate('getComputedStyle(document.querySelector(".ui-badge--info")).color==="rgb(37, 99, 235)"'),'collecting badge blue')
  check(await evaluate('!!document.querySelector(".ui-badge--success")&&!!document.querySelector(".ui-badge--neutral")'),'ended success and pending neutral badges')
  await evaluate('[...document.querySelectorAll(".ui-table button")].find(n=>n.getAttribute("aria-label")==="Chỉnh sửa").focus()')
  await until('document.querySelector("[role=tooltip]")?.textContent==="Chỉnh sửa"')
  check(await evaluate('document.querySelectorAll("[role=tooltip]").length===1&&!document.activeElement.hasAttribute("title")'),'single keyboard tooltip and no HTML title')
  await cmd('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape'});await cmd('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape'})
  await fill('periods-search','NO_MATCH_COMPLETION_947291');await click('Tìm kiếm');await until('document.querySelector(".ui-page-state--empty")')
  check(await evaluate('document.querySelector(".ui-table tbody").textContent.includes("Chưa có dữ liệu")'),'empty search state')
  await click('Xóa bộ lọc');await until('document.querySelectorAll(".ui-table tbody tr").length===20')
  fault='delay';await cmd('Fetch.enable',{patterns:[{urlPattern:'*/api/fee-periods?*',requestStage:'Request'}]});await cmd('Page.navigate',{url:base+'/fee-periods'})
  await until('document.querySelector(".ui-page-state--loading")');check(true,'list loading state');await until('document.querySelectorAll(".ui-table tbody tr").length===20')
  fault='fail';await go('/fee-periods');await until('document.querySelector(".ui-page-state--error")');check(await evaluate('document.querySelectorAll(".ui-table tbody tr").length===1'),'list error hides stale rows')
  fault='';await cmd('Fetch.disable');await click('Thử lại');await until('document.querySelectorAll(".ui-table tbody tr").length===20');check(true,'list retry recovers real data')
  fault='fail';await cmd('Fetch.enable',{patterns:[{urlPattern:'*/api/fee-periods/statistics*',requestStage:'Request'}]});await go('/fee-periods');await until('document.querySelector(".field-error[role=alert]")')
  check(await evaluate('[...document.querySelectorAll(".ui-stat-card-value")].every(n=>n.textContent==="—")'),'statistics error shows unknown rather than fake zero')
  fault='';await cmd('Fetch.disable');await click('Thử lại');await until('[...document.querySelectorAll(".ui-stat-card-value")].some(n=>n.textContent!=="—")');check(true,'statistics retry recovers')
  check(writes.length===0,'state and tooltip checks never mutate financial data');check(errors.length===0,'no uncaught browser errors')
  for(const width of [1440,390]) {
    await cmd('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:false});await go('/fee-periods');await until('document.querySelectorAll(".ui-table tbody tr").length===20');await screenshot('completion-list-final-'+width)
    await go('/fee-periods/9003');await until('document.querySelector(".period-timing-details")');await screenshot('completion-detail-final-'+width)
  }
  console.log('PASS '+results.length+' read-only Phase 10 UI state assertions')
} catch(error) { console.error('FAIL',error.message);process.exitCode=1;if(sessionId)await screenshot('completion-states-failure').catch(()=>{}) }
finally { await fs.writeFile('.local/completion-states-results.json',JSON.stringify({schema,results,errors},null,2));if(contextId)await cmd('Target.disposeBrowserContext',{browserContextId:contextId});ws.close() }

