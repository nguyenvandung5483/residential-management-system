export type IntakePerson = {
  fullName: string; birthDate: string; gender: string; identityNumber: string; phone: string
}
export type IntakeMember = IntakePerson & { relationship: string }
export type IntakeDraft = {
  apartmentId: string; moveInDate: string; note: string
  representative: IntakePerson & { email: string; note: string }
  account: { username: string; password: string }
  members: IntakeMember[]
}
export type IntakeErrors = Record<string, string>

function validDate(value: string) {
  return /^\d{4}-\d{2}-\d{2}$/.test(value) && Number.isFinite(Date.parse(value))
    && new Date(value).toISOString().slice(0, 10) === value
}

export function validatePerson(person: IntakePerson, today: string): IntakeErrors {
  const errors: IntakeErrors = {}
  if (!person.fullName.trim() || person.fullName.trim().length > 120) errors.fullName = 'Họ và tên cần từ 1 đến 120 ký tự.'
  if (!validDate(person.birthDate)) errors.birthDate = 'Vui lòng nhập ngày sinh hợp lệ.'
  else if (person.birthDate > today) errors.birthDate = 'Ngày sinh không được ở tương lai.'
  if (!['MALE', 'FEMALE', 'OTHER'].includes(person.gender)) errors.gender = 'Vui lòng chọn giới tính.'
  if (!/^[0-9]{12}$/.test(person.identityNumber.trim())) errors.identityNumber = 'Số định danh phải gồm đúng 12 chữ số.'
  if (person.phone.trim() && !/^\+?[0-9]{7,15}$/.test(person.phone.trim())) errors.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
  return errors
}

export function validateMember(member: IntakeMember, today: string): IntakeErrors {
  const errors = validatePerson(member, today)
  const relationship = member.relationship.trim()
  if (!relationship || relationship.length > 60) errors.relationship = 'Vui lòng chọn quan hệ với chủ hộ.'
  else if (['HEAD', 'CHỦ HỘ', 'CHU HO'].includes(relationship.toUpperCase())) errors.relationship = 'Không thể thêm chủ hộ thứ hai.'
  return errors
}

// Validate the current step and all preceding steps before moving forward.
export function validateIntake(draft: IntakeDraft, step: number, today: string): IntakeErrors {
  const errors: IntakeErrors = {}
  if (!/^[1-9][0-9]*$/.test(draft.apartmentId)) errors.apartmentId = 'Vui lòng chọn căn hộ trống.'
  if (!validDate(draft.moveInDate)) errors.moveInDate = 'Vui lòng nhập ngày chuyển vào hợp lệ.'
  if (draft.note.trim().length > 255) errors.note = 'Ghi chú tối đa 255 ký tự.'
  if (step < 1) return errors
  for (const [key, message] of Object.entries(validatePerson(draft.representative, today))) errors[`representative.${key}`] = message
  if (draft.representative.note.trim().length > 255) errors['representative.note'] = 'Ghi chú tối đa 255 ký tự.'
  const email = draft.representative.email.trim()
  if (email && (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))) errors['account.email'] = 'Email chưa hợp lệ.'
  if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/.test(draft.account.username.trim())) errors['account.username'] = 'Tên đăng nhập gồm 3–64 chữ, số hoặc dấu . _ -; bắt đầu bằng chữ hoặc số.'
  const password = draft.account.password
  if (!password.trim() || password.length < 6 || new TextEncoder().encode(password).length > 72) errors['account.password'] = 'Mật khẩu từ 6 ký tự, tối đa 72 byte UTF-8 và không chỉ gồm khoảng trắng.'
  if (draft.members.some(member => member.identityNumber.trim() === draft.representative.identityNumber.trim())) errors['representative.identityNumber'] = 'Số định danh trùng với thành viên trong hộ.'
  if (step < 2) return errors
  const seen = new Set([draft.representative.identityNumber.trim()])
  draft.members.forEach((member, index) => {
    const memberErrors = validateMember(member, today)
    const identity = member.identityNumber.trim()
    if (seen.has(identity)) memberErrors.identityNumber = 'Số định danh trùng trong danh sách tiếp nhận.'
    seen.add(identity)
    for (const [key, message] of Object.entries(memberErrors)) errors[`members[${index}].${key}`] = message
  })
  return errors
}

export function intakeErrorStep(key: string) {
  if (key.startsWith('members')) return 2
  if (key.startsWith('representative') || key.startsWith('account')) return 1
  return 0
}

export function intakeFieldLabel(key: string) {
  const labels: Record<string, string> = {
    apartmentId: 'Căn hộ', moveInDate: 'Ngày chuyển vào', note: 'Ghi chú',
    fullName: 'Họ và tên', birthDate: 'Ngày sinh', gender: 'Giới tính', relationship: 'Quan hệ với chủ hộ',
    identityNumber: 'Số CCCD / Số định danh cá nhân', phone: 'Số điện thoại',
    username: 'Tên đăng nhập', password: 'Mật khẩu', email: 'Email',
  }
  const memberIndex = key.match(/^members\[(\d+)\]/)?.[1]
  const prefix = memberIndex !== undefined ? `Thành viên ${Number(memberIndex) + 1}`
    : key.startsWith('representative') ? 'Chủ hộ' : key.startsWith('account') ? 'Tài khoản' : ''
  return [prefix, labels[key.split('.').at(-1)!] || key].filter(Boolean).join(' — ')
}

export function normalizeIntakeErrors(errors: IntakeErrors): IntakeErrors {
  return Object.fromEntries(Object.entries(errors).map(([key, message]) => [key.replace(/^members\.(\d+)\./, 'members[$1].'), message]))
}
