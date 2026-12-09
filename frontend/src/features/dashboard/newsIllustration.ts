export function getNewsIllustration(categoryOrTitle: string): string {
  const text = (categoryOrTitle || '').toLowerCase()

  let bg1 = '#eff6ff'
  let bg2 = '#dbeafe'
  let accent = '#2563eb'
  let label = 'TIN TỨC'
  // Default: newspaper/document icon
  let iconPath = '<path d="M282 100h36v7h-36zm0 14h36v7h-36zm0 14h24v7h-24z" fill="CURRENT"/>'

  if (text.includes('bảo trì') || text.includes('sửa chữa') || text.includes('thang máy')) {
    bg1 = '#fff7ed'
    bg2 = '#ffedd5'
    accent = '#ea580c'
    label = 'BẢO TRÌ'
    // Wrench / tool icon
    iconPath = '<path d="M317 97a11 11 0 0 0-14 14l-18 18a4 4 0 0 0 6 6l18-18a11 11 0 0 0 14-14l-5 5-5-5 4-6z" fill="CURRENT"/>'
  } else if (text.includes('sự kiện') || text.includes('lễ') || text.includes('giáng sinh') || text.includes('tết')) {
    bg1 = '#fefce8'
    bg2 = '#fef08a'
    accent = '#ca8a04'
    label = 'SỰ KIỆN'
    // Star icon
    iconPath = '<path d="M300 94l6 13 14 2-10 10 2 14-12-7-12 7 2-14-10-10 14-2z" fill="CURRENT"/>'
  } else if (text.includes('thông báo') || text.includes('quy định') || text.includes('lịch')) {
    bg1 = '#f0fdf4'
    bg2 = '#dcfce7'
    accent = '#16a34a'
    label = 'THÔNG BÁO'
    // Bell icon
    iconPath = '<path d="M300 95a12 12 0 0 0-12 12v10l-4 5v3h32v-3l-4-5v-10a12 12 0 0 0-12-12zm-4 33a4 4 0 0 0 8 0z" fill="CURRENT"/>'
  } else if (text.includes('hoạt động') || text.includes('cộng đồng') || text.includes('quyên góp')) {
    bg1 = '#faf5ff'
    bg2 = '#f3e8ff'
    accent = '#9333ea'
    label = 'HOẠT ĐỘNG'
    // Heart / community icon
    iconPath = '<path d="M300 135l-15-14c-6-6-6-15 0-21 5-5 13-5 15 1 2-6 10-6 15-1 6 6 6 15 0 21l-15 14z" fill="CURRENT"/>'
  }

  const renderedIcon = iconPath.replace(/CURRENT/g, accent)

  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="600" height="260" viewBox="0 0 600 260">
    <defs>
      <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="${bg1}"/>
        <stop offset="100%" stop-color="${bg2}"/>
      </linearGradient>
    </defs>
    <rect width="600" height="260" fill="url(#g)"/>
    <circle cx="520" cy="40" r="90" fill="${accent}" fill-opacity="0.08"/>
    <circle cx="80" cy="220" r="70" fill="${accent}" fill-opacity="0.08"/>
    <rect x="255" y="72" width="90" height="90" rx="22" fill="#ffffff" fill-opacity="0.95"/>
    ${renderedIcon}
    <text x="300" y="198" text-anchor="middle" font-family="system-ui, -apple-system, sans-serif" font-size="14" font-weight="700" letter-spacing="2" fill="${accent}">${label}</text>
  </svg>`

  return `data:image/svg+xml;utf8,${encodeURIComponent(svg)}`
}
