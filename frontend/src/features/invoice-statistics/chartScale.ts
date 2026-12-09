export function moneyChartScale(values: number[]) {
  const peak = Math.max(0, ...values.filter(Number.isFinite))
  const rawStep = (peak || 4) / 4
  const magnitude = 10 ** Math.floor(Math.log10(rawStep))
  const step = Math.max(1, ([1, 2, 5, 10].find(value => value * magnitude >= rawStep) ?? 10) * magnitude)
  // Leave room above the highest bar for its value label.
  const ceiling = step * Math.max(4, Math.ceil(peak / step) + (peak % step === 0 ? 1 : 0))
  const divisor = ceiling >= 1_000_000_000 ? 1_000_000_000 : ceiling >= 1_000_000 ? 1_000_000 : ceiling >= 1_000 ? 1_000 : 1
  return {
    ceiling, divisor,
    unit: divisor === 1_000_000_000 ? 'tỷ đồng' : divisor === 1_000_000 ? 'triệu đồng' : divisor === 1_000 ? 'nghìn đồng' : 'đồng',
    ticks: Array.from({ length: ceiling / step + 1 }, (_, index) => ceiling - index * step),
    format: (value: number) => (value / divisor).toLocaleString('vi-VN', { maximumFractionDigits: 2 }),
  }
}
