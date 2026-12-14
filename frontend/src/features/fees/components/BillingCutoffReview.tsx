import './billing-cutoff-review.css'

export type PayerChoice = { apartmentId: string; optionKey: string }
export type CutoffCheck = {
  cutoff: string
  issues: { code?: string; apartmentId: string; apartmentCode: string; message: string; options: { key: string; label: string }[] }[]
  payers: { apartmentCode: string; householdId: string; payerName: string }[]
}

export function BillingCutoffReview({ check, disabled, choices, onChoose }: {
  check: CutoffCheck; disabled: boolean; choices: Record<string, string>
  onChoose: (apartmentId: string, optionKey: string) => void
}) {
  if (check.issues.length === 0) return null
  return <section className="billing-cutoff-review" aria-label="Chọn hộ chịu phí">
    <p className="ui-hint">{check.issues.some(i => i.code === 'MONTHLY_COMMON_PAYER_REQUIRED') ? 'Chọn một hộ chịu phí dịch vụ/quản lý cho mỗi căn hộ. Phí gửi xe được lập hóa đơn riêng theo lịch sử của từng hộ trong tháng sử dụng.' : 'Chọn hộ chịu phí cho các căn hộ dưới đây trong đợt thu này.'}</p>
    {check.issues.map(issue => <fieldset className="billing-cutoff-issue" key={issue.apartmentId} disabled={disabled}>
      <legend>Căn {issue.apartmentCode} — Tính tiền cho hộ nào?</legend>
      {issue.options?.length > 0 ? issue.options.map(option => <label className="billing-payer-option" key={option.key}>
        <input type="radio" name={`payer-${issue.apartmentId}`} value={option.key}
          checked={choices[issue.apartmentId] === option.key} onChange={() => onChoose(issue.apartmentId, option.key)} />
        <span>{option.label}</span>
      </label>) : <p className="field-error" role="alert">{issue.message}</p>}
    </fieldset>)}
  </section>
}
