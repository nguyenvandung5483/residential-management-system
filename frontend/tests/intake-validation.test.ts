import test from 'node:test'
import assert from 'node:assert/strict'
import { validateIntake, validateMember, normalizeIntakeErrors, intakeErrorStep, intakeFieldLabel } from '../src/features/households/intakeValidation.ts'
import type { IntakeDraft } from '../src/features/households/intakeValidation.ts'

const today = '2026-12-02'
const valid = (): IntakeDraft => ({
  apartmentId: '1', moveInDate: today, note: '',
  representative: { fullName: 'Chủ hộ', birthDate: '1999-01-01', gender: 'MALE', identityNumber: '038199000000', phone: '0360000000', email: '', note: '' },
  account: { username: 'house101', password: 'InitialPassword' },
  members: [{ fullName: 'Thành viên', birthDate: '2002-03-03', gender: 'FEMALE', relationship: 'Vợ', identityNumber: '038206000001', phone: '' }],
})

test('step 1 blocks missing residence data, without validating later steps', () => {
  const draft = valid()
  draft.representative.fullName = ''
  draft.account.password = ''
  assert.deepEqual(validateIntake(draft, 0, today), {})
  draft.apartmentId = ''
  draft.moveInDate = '2026-02-30'
  assert.deepEqual(Object.keys(validateIntake(draft, 0, today)), ['apartmentId', 'moveInDate'])
})

test('step 2 identifies each invalid owner/account field and blocks advancement', () => {
  const draft = valid()
  draft.representative = { fullName: '', birthDate: '2026-12-03', gender: '', identityNumber: '123abc', phone: 'wrong', email: 'invalid', note: '' }
  draft.account = { username: 'a', password: 'short' }
  const errors = validateIntake(draft, 1, today)
  assert.equal(Object.keys(errors).length, 8)
  assert.ok(Object.keys(errors).every(key => intakeErrorStep(key) === 1))
})

test('step 3 revalidates stored members and points to the exact member and field', () => {
  const draft = valid()
  assert.deepEqual(validateIntake(draft, 2, today), {})
  draft.members[0].identityNumber = '123'
  draft.members[0].gender = ''
  const errors = validateIntake(draft, 2, today)
  assert.ok(errors['members[0].identityNumber'])
  assert.ok(errors['members[0].gender'])
  assert.equal(intakeErrorStep('members[0].identityNumber'), 2)
  assert.match(intakeFieldLabel('members[0].identityNumber'), /Thành viên 1.*Số CCCD/)
})

test('duplicate identities and second HEAD are rejected; missing phone is accepted', () => {
  const draft = valid()
  assert.deepEqual(validateMember(draft.members[0], today), {})
  draft.members[0].identityNumber = draft.representative.identityNumber
  draft.members[0].relationship = 'HEAD'
  const errors = validateIntake(draft, 2, today)
  assert.ok(errors['representative.identityNumber'])
  assert.ok(errors['members[0].identityNumber'])
  assert.ok(errors['members[0].relationship'])
  draft.members[0].identityNumber = '038206000001'
  draft.members[0].relationship = 'Vợ'
  draft.members.push({ ...draft.members[0] })
  assert.ok(validateIntake(draft, 2, today)['members[1].identityNumber'])
})

test('confirmation rechecks prior steps; single owner and optional phone are valid', () => {
  const draft = valid()
  draft.members = []
  draft.representative.phone = ''
  assert.deepEqual(validateIntake(draft, 3, today), {})
  draft.representative.birthDate = '2026-02-29'
  assert.ok(validateIntake(draft, 3, today)['representative.birthDate'])
  draft.account.password = 'ấ'.repeat(25)
  assert.ok(validateIntake(draft, 3, today)['account.password'])
})

test('server errors retain exact member paths and step destinations', () => {
  const errors = normalizeIntakeErrors({ 'members.1.phone': 'Sai số điện thoại', 'members[0].identityNumber': 'Đã tồn tại', 'account.username': 'Đã tồn tại' })
  assert.equal(errors['members[1].phone'], 'Sai số điện thoại')
  assert.equal(errors['members[0].identityNumber'], 'Đã tồn tại')
  assert.equal(intakeErrorStep('account.username'), 1)
  assert.equal(intakeErrorStep('apartmentId'), 0)
})
