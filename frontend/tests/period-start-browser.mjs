// Frontend-only acceptance: every /api request is intercepted; no backend or database is used.
import fs from 'node:fs/promises'
const base = process.env.PERIOD_START_UI_URL || 'http://127.0.0.1:5196'
if (!['127.0.0.1', 'localhost'].includes(new URL(base).hostname)) throw new Error('Use a local frontend')
const debug = process.env.PERIOD_START_DEBUG_URL || 'http://127.0.0.1:9346'
const version = await (await fetch(debug + '/json/version')).json()
const ws = new WebSocket(version.webSocketDebuggerUrl)
await new Promise(resolve => ws.addEventListener('open', resolve, { once: true }))
let sequence = 0, sessionId, contextId, role = 'ADMIN', mode = 'success', startDelay = 0, period
const pending = new Map(), results = [], errors = [], writes = [], unexpected = []
const stamp = '2026-12-04T03:00:00.123456Z'
const response = { periodId: '101', collectionStartedAt: stamp, invoiceCount: 1, skippedApartmentCount: 2, totalAmount: '960000' }
function reset() {
  mode = 'success'; startDelay = 0
  period = { id: '101', year: 2026, month: 12, name: 'Thu phí tháng 12/2026', description: null, displayName: '12/2026', status: 'OPEN',
    displayState: 'NOT_STARTED', collectionStartedAt: null, pricingLockedAt: null, closedAt: null, createdBy: '1', createdAt: stamp,
    dueDate: '2026-12-20', expectedEndDate: '2026-12-31', serviceFeeState: 'APPLIES', managementFeeState: 'APPLIES', serviceUnitPrice: '5000.00', managementUnitPrice: '7000.00' }
}
reset()
const items = [{ id: '1', feeTypeId: '1', feeCode: 'SERVICE', feeName: 'Phí dịch vụ', unit: 'VND/M2/MONTH', unitPrice: '5000.00', feeActive: true, createdAt: stamp },
  { id: '2', feeTypeId: '2', feeCode: 'MANAGEMENT', feeName: 'Phí quản lý', unit: 'VND/M2/MONTH', unitPrice: '7000.00', feeActive: true, createdAt: stamp }]
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
function cmd(method, params = {}) {
  const id = ++sequence
  return new Promise((resolve, reject) => { pending.set(id, { resolve, reject }); ws.send(JSON.stringify({ id, method, params, ...(!method.startsWith('Target.') && sessionId ? { sessionId } : {}) })) })
}
ws.addEventListener('message', async event => {
  const message = JSON.parse(event.data)
  if (message.id) { const callback = pending.get(message.id); pending.delete(message.id); message.error ? callback?.reject(new Error(JSON.stringify(message.error))) : callback?.resolve(message.result); return }
  if (message.method === 'Runtime.exceptionThrown') errors.push(message.params.exceptionDetails.text)
  if (message.method !== 'Fetch.requestPaused') return
  const { requestId, request } = message.params
  const path = new URL(request.url).pathname
  let data, status = 200
  try {
    if (request.method !== 'GET') writes.push({ path, method: request.method, body: request.postData, headers: request.headers })
    if (path === '/api/auth/me') { status = role === 'GUEST' ? 401 : 200; data = status === 401 ? { code: 'UNAUTHENTICATED' } : { id: 1, username: 'fixture', fullName: 'Frontend test', role } }
    else if (path === '/api/auth/csrf') data = { headerName: 'X-CSRF-TOKEN', token: 'task06-fixture' }
    else if (path === '/api/fee-periods/101/start' && request.method === 'POST') {
      await delay(startDelay)
      if (mode === 'ambiguous') { status = 409; data = { code: 'INVOICE_CUTOFF_TIME_AMBIGUOUS', message: 'Ngày chốt trùng ngày thay đổi cư trú, cần đối chiếu dữ liệu.' } }
      else if (mode === 'forbidden') { status = 403; data = { code: 'FORBIDDEN', message: 'Bạn không có quyền bắt đầu thu phí.' } }
      else if (mode === 'closed') { period.status = 'CLOSED'; period.displayState = 'ENDED'; period.closedAt = stamp; status = 409; data = { code: 'FEE_PERIOD_CLOSED', message: 'Đợt thu phí đã kết thúc.' } }
      else {
        period.displayState = 'COLLECTING'; period.pricingLockedAt = stamp; period.collectionStartedAt = stamp
        if (mode === 'lost-response') { await cmd('Fetch.failRequest', { requestId, errorReason: 'Failed' }); return }
        data = response
      }
    } else if (path === '/api/fee-periods/101/timing' && request.method === 'PUT') {
      period.expectedEndDate = JSON.parse(request.postData).expectedEndDate; data = {}
    } else if (request.method !== 'GET') { unexpected.push(path); status = 400; data = { message: 'Unexpected write blocked' } }
    else if (path === '/api/fee-periods/statistics') data = { total: 1, notStarted: period.displayState === 'NOT_STARTED' ? 1 : 0, collecting: period.displayState === 'COLLECTING' ? 1 : 0, ended: period.displayState === 'ENDED' ? 1 : 0 }
    else if (path === '/api/fee-periods') data = { items: [period], page: 0, size: 20, totalElements: 1, totalPages: 1 }
    else if (path === '/api/fee-periods/101') data = { period, items: period.managementFeeState === 'APPLIES' ? items : items.slice(0, 1) }
    else if (path === '/api/fee-periods/101/timing') data = { revision: '0', actualStartedAt: period.collectionStartedAt, dueDate: period.dueDate, expectedEndDate: period.expectedEndDate, actualEndedAt: period.closedAt, canEdit: period.status === 'OPEN', canEditDueDate: !period.pricingLockedAt, blockedReason: null }
    else { unexpected.push(path); status = 404; data = {} }
    await cmd('Fetch.fulfillRequest', { requestId, responseCode: status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: Buffer.from(JSON.stringify(data)).toString('base64') })
  } catch (error) { if (!/InterceptionId|interception|session/i.test(error.message)) errors.push(error.message) }
})
async function evaluate(expression) { const r = await cmd('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text); return r.result.value }
async function until(expression) { for (let n = 0; n < 160; n++) { if (await evaluate(`(()=>{try{return Boolean(${expression})}catch{return false}})()`)) return; await delay(50) }; throw new Error('Timeout: ' + expression) }
function check(condition, message) { if (!condition) throw new Error(message); results.push(message) }
async function go(path) { await cmd('Page.navigate', { url: base + path }); await until('document.readyState === "complete" && (document.querySelector("h1") || document.querySelector(".login-card"))'); await until('!document.querySelector(".ui-spinner")'); await delay(120) }
async function click(label) { await evaluate(`(()=>{const scope=document.querySelector('dialog[open]')||document;const b=[...scope.querySelectorAll('button')].find(b=>b.getClientRects().length&&(b.textContent.trim()===${JSON.stringify(label)}||b.getAttribute('aria-label')===${JSON.stringify(label)}));if(!b)throw new Error('Missing '+${JSON.stringify(label)});b.focus();b.click()})()`); await delay(60) }
const startCount = () => writes.filter(w => w.path.endsWith('/start')).length
async function openStart() { await click('Bắt đầu thu phí'); await until('document.querySelector("dialog[open]")?.textContent.includes("khóa khoản phí")') }
async function screenshot(name) { await fs.writeFile(`.local/task06-${name}.png`, Buffer.from((await cmd('Page.captureScreenshot', { format: 'png' })).data, 'base64')) }
try {
  contextId = (await cmd('Target.createBrowserContext')).browserContextId
  const target = await cmd('Target.createTarget', { url: 'about:blank', browserContextId: contextId })
  sessionId = (await cmd('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Fetch.enable', { patterns: [{ urlPattern: base + '/api/*' }] })
  await cmd('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await go('/fee-periods'); await until(`document.querySelector('button[aria-label="Bắt đầu thu phí"]')`)
  check(await evaluate(`!!document.querySelector('button[aria-label="Bắt đầu thu phí"] svg')`), 'List has start action using existing icon system')
  await openStart(); check(await evaluate('document.querySelector("dialog[open]").textContent.includes("gửi thông báo")'), 'Confirmation explains invoices, notices and price lock')
  await click('Hủy'); check(startCount() === 0, 'Cancel sends no start request')
  await go('/fee-periods/101'); await openStart(); startDelay = 700
  await evaluate(`(()=>{const b=[...document.querySelectorAll('dialog[open] button')].find(b=>b.textContent.trim()==='Bắt đầu thu phí');b.click();b.click()})()`)
  await until('document.querySelector("dialog[open]")?.getAttribute("aria-busy")==="true"')
  check(await evaluate('[...document.querySelectorAll("dialog[open] button")].every(b=>b.disabled)'), 'Pending disables confirm, cancel and close')
  await until('document.querySelector("dialog[open]")?.textContent.includes("Đã bắt đầu thu phí")')
  check(startCount() === 1, 'Double click submits one POST')
  const post = writes.find(w => w.path.endsWith('/start'))
  check(Object.entries(post.headers).some(([key, value]) => key.toLowerCase() === 'x-csrf-token' && value === 'task06-fixture') && post.body === '{}', 'POST uses fresh CSRF and empty body')
  check(await evaluate('document.querySelector(".period-start-result").textContent.includes("960.000")'), 'Success shows 960,000 VND from response')
  check(await evaluate('document.querySelector(".period-start-result").textContent.includes("Hóa đơn phát hành1") && document.querySelector(".period-start-result").textContent.includes("Căn hộ bỏ qua2")'), 'Success shows invoice and skipped counts')
  await screenshot('success-1440'); await click('Đã hiểu'); await go('/fee-periods/101')
  check(await evaluate(`!document.querySelector('button[aria-label="Chỉnh sửa"]') && ![...document.querySelectorAll('button')].some(b=>b.textContent.trim()==='Bắt đầu thu phí'||b.textContent.trim()==='Bổ sung khoản phí')`), 'Reload reads backend collecting state and removes editable fee actions')
  check(await evaluate('document.body.textContent.includes("04/12/2026") && document.body.textContent.includes("Bắt đầu thực tế")'), 'Backend start timestamp persists after reload')
  check(await evaluate('document.querySelector(".ui-table").textContent.includes("5.000") && document.querySelector(".ui-table").textContent.includes("7.000")'), 'Locked table retains both backend rates')
  await evaluate(`document.querySelector('.ui-tooltip-anchor[aria-disabled="true"]').focus()`)
  await until('document.querySelector("[role=tooltip]")?.textContent.includes("đã khóa")')
  check(true, 'Locked control has keyboard-accessible explanation tooltip')
  await click('Chỉnh sửa thời gian'); await until('document.getElementById("period-expected-end")')
  check(await evaluate('document.getElementById("period-due-date").readOnly && !document.getElementById("period-expected-end").disabled'), 'Due date locked while expected end stays editable')
  await evaluate(`(()=>{const n=document.getElementById('period-expected-end');Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(n,'2027-01-02');n.dispatchEvent(new Event('input',{bubbles:true}))})()`)
  await click('Lưu thời gian'); await until('!document.querySelector("dialog[open]")'); check(period.expectedEndDate === '2027-01-02', 'Expected end can be saved after start')
  for (const width of [1440, 768, 390]) {
    await cmd('Emulation.setDeviceMetricsOverride', { width, height: 1000, deviceScaleFactor: 1, mobile: false }); await go('/fee-periods/101')
    check(await evaluate('document.documentElement.scrollWidth<=innerWidth+1'), `No page overflow at ${width}px`); await screenshot(`locked-${width}`)
  }
  reset(); period.managementFeeState = 'NOT_APPLICABLE'; await go('/fee-periods/101')
  check(await evaluate('[...document.querySelectorAll("button")].find(b=>b.textContent.trim()==="Bắt đầu thu phí").disabled'), 'Missing required management fee blocks start')
  for (const fault of ['ambiguous', 'forbidden', 'closed', 'lost-response']) {
    reset(); mode = fault; await go('/fee-periods/101'); await openStart(); const before = startCount(); await click('Bắt đầu thu phí')
    await until('document.querySelector("dialog[open] [role=alert]")')
    check(await evaluate('!document.querySelector(".period-start-result")'), `${fault}: never shows fake success`)
    check(startCount() === before + 1, `${fault}: no automatic POST retry`)
    if (fault === 'lost-response') check(await evaluate('document.querySelector("[role=alert]").textContent.includes("Chưa xác nhận")'), 'Lost response explains uncertain outcome')
    await click('Hủy'); if (fault === 'closed' || fault === 'lost-response') check(await evaluate('![...document.querySelectorAll("button")].some(b=>b.textContent.trim()==="Bắt đầu thu phí")'), `${fault}: backend recheck updates action state`)
  }
  role = 'STAFF'; reset(); await go('/fee-periods'); await openStart(); await click('Bắt đầu thu phí'); await until('document.querySelector(".period-start-result")'); check(true, 'Staff can start from list and see result'); await click('Đã hiểu')
  for (const blockedRole of ['RESIDENT', 'GUEST']) {
    role = blockedRole; const before = startCount(); await go('/fee-periods/101')
    check(await evaluate('!document.body.textContent.includes("Bắt đầu thu phí")'), `${blockedRole}: protected route exposes no start control`)
    check(startCount() === before, `${blockedRole}: no start POST`)
  }
  check(unexpected.length === 0, 'All API calls matched frontend fixtures; no backend traffic')
  check(errors.length === 0, 'No browser runtime exceptions')
  await fs.writeFile('.local/task06-browser-results.json', JSON.stringify({ passed: results.length, results, errors, unexpected, writes }, null, 2))
  console.log(`PASS ${results.length} frontend assertions; all API traffic mocked`)
} catch (error) {
  await screenshot('failure').catch(() => {})
  await fs.writeFile('.local/task06-browser-results.json', JSON.stringify({ results, errors, unexpected, writes, failure: error.message }, null, 2))
  throw error
} finally { if (contextId) await cmd('Target.disposeBrowserContext', { browserContextId: contextId }); ws.close() }
