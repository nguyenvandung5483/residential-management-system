import React from 'react'
import { createRoot } from 'react-dom/client'
import { HouseholdCreateModal } from '../src/features/households/components/HouseholdCreateModal'

let creates = 0
let rejectFinalMember = true
let completed = false
const checks: string[] = []
const response = (body: unknown, status = 200) => new Response(status === 204 ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
window.fetch = async (input, options) => {
  const path = String(input)
  if (path.includes('apartment-candidates')) return response({ items: [{ id: '1', code: '101', floor: 1, area: '100' }], totalPages: 1 })
  if (path.endsWith('/auth/csrf')) return response({ headerName: 'X-CSRF-TOKEN', token: 'fixture' })
  const payload = JSON.parse(String(options?.body || '{}'))
  if (path.includes('/household-intake/validate')) {
    if (payload.account?.username === 'taken') return response({ message: 'Tên đăng nhập đã tồn tại', fieldErrors: { 'account.username': 'Tên đăng nhập đã tồn tại' } }, 409)
    return response(null, 204)
  }
  if (path.endsWith('/household-intake')) {
    creates++
    if (rejectFinalMember) return response({ message: 'Dữ liệu chưa hợp lệ', fieldErrors: { 'members[0].identityNumber': 'Định danh đã được tiếp nhận bởi nhân viên khác' } }, 409)
    return response({ id: '123' }, 201)
  }
  throw new Error('Unexpected request: ' + path)
}
const wait = () => new Promise(resolve => setTimeout(resolve, 70))
function assert(condition: unknown, label: string) { if (!condition) throw new Error(label); checks.push(label) }
function button(label: string) {
  const node = Array.from(document.querySelectorAll<HTMLButtonElement>('button')).find(node => node.textContent?.trim() === label && node.getClientRects().length)
  if (!node) throw new Error('Missing button: ' + label)
  return node
}
async function waitFor(condition: () => unknown) {
  for (let count = 0; count < 100; count++) { if (condition()) return; await wait() }
  throw new Error('Timed out waiting for render')
}
async function click(label: string) {
  await waitFor(() => !button(label).disabled)
  button(label).click()
  await wait()
  await waitFor(() => document.querySelector('form')?.getAttribute('aria-busy') === 'false')
  await wait()
}
async function fill(id: string, value: string) {
  if (document.getElementById(id)?.getAttribute('role') === 'combobox') {
    const trigger = document.getElementById(id) as HTMLButtonElement
    trigger.focus(); trigger.click(); await wait()
    const option = [...document.querySelectorAll<HTMLElement>('.ui-dropdown-option')].find(node => node.dataset.value === value)
    if (!option) throw new Error('Missing option: ' + value)
    option.click(); await wait(); return
  }
  const node = document.getElementById(id) as HTMLInputElement | HTMLSelectElement
  if (!node) throw new Error('Missing input: ' + id)
  const prototype = node instanceof HTMLSelectElement ? HTMLSelectElement.prototype : HTMLInputElement.prototype
  Object.getOwnPropertyDescriptor(prototype, 'value')!.set!.call(node, value)
  node.dispatchEvent(new Event(node instanceof HTMLSelectElement ? 'change' : 'input', { bubbles: true }))
  await wait()
}
const activeStep = () => document.querySelector('[aria-current="step"]')?.textContent
async function run() {
  createRoot(document.getElementById('root')!).render(<HouseholdCreateModal onClose={() => {}} onCreated={() => { completed = true }} />)
  await waitFor(() => (document.getElementById('household-apartmentId') as HTMLButtonElement)?.value === '1')
  await click('Tiếp tục →')
  assert(activeStep()?.includes('Chủ hộ'), 'Residence advances only to owner step')
  await click('Tiếp tục →')
  assert(activeStep()?.includes('Chủ hộ') && document.getElementById('household-account-username-error'), 'Invalid owner blocks next and shows field error')
  await fill('household-account-username', 'taken')
  await fill('household-account-password', 'InitialPassword')
  await fill('household-representative-fullName', 'Trần Nhật Khánh')
  await fill('household-representative-birthDate', '1999-01-01')
  await fill('household-representative-gender', 'MALE')
  await fill('household-representative-identityNumber', '038199000000')
  await click('Tiếp tục →')
  assert(activeStep()?.includes('Chủ hộ') && document.getElementById('household-account-username-error')?.textContent?.includes('đã tồn tại'), 'Server duplicate username blocks step and appears inline')
  await fill('household-account-username', 'house101')
  await click('Tiếp tục →')
  await click('+ Thêm thành viên')
  await click('Lưu thành viên')
  assert(document.getElementById('intake-member-fullName-error'), 'Invalid member displays exact input errors')
  await click('Tiếp tục →')
  assert(activeStep()?.includes('Thành viên'), 'Unsaved editor blocks next')
  await fill('intake-member-fullName', 'Nguyễn Thị Lan')
  await fill('intake-member-birthDate', '2002-03-03')
  await fill('intake-member-gender', 'FEMALE')
  await fill('intake-member-identityNumber', '038206000001')
  await click('Lưu thành viên')
  await click('Tiếp tục →')
  assert(activeStep()?.includes('Xác nhận') && creates === 0, 'Step 3 next reaches confirmation without submitting intake')
  await click('Tiếp nhận hộ gia đình')
  assert(creates === 1 && activeStep()?.includes('Thành viên'), 'Final server member error returns to correct step')
  assert(document.getElementById('intake-member-identityNumber-error')?.textContent?.includes('nhân viên khác'), 'Server member error opens exact editor and field')
  await fill('intake-member-identityNumber', '038206000002')
  await click('Lưu thành viên')
  rejectFinalMember = false
  await click('Tiếp tục →')
  assert(creates === 1, 'Retry navigation still does not create household')
  await click('Tiếp nhận hộ gia đình')
  assert(completed && creates === 2, 'Only explicit final confirmation submits successfully')
}
run().then(() => { document.getElementById('result')!.textContent = 'PASS\n' + checks.join('\n') }).catch(error => { document.getElementById('result')!.textContent = 'FAIL: ' + error.message + '\n' + checks.join('\n') })
