const allowed = new Set(['P', 'BR', 'STRONG', 'B', 'EM', 'I', 'U', 'H2', 'H3', 'BLOCKQUOTE', 'UL', 'OL', 'LI', 'A', 'IMG', 'FIGURE', 'FIGCAPTION', 'HR', 'DIV', 'SPAN'])

export function safeArticleUrl(value: string, image = false): boolean {
  if (image && /^data:image\/(png|jpeg|webp|gif);base64,[a-z\d+/=\s]+$/i.test(value)) return true
  try { return ['https:', 'http:', ...(!image ? ['mailto:'] : [])].includes(new URL(value).protocol) } catch { return false }
}

export function escapeArticleText(value: string): string {
  return value.replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]!)
}

/** A single allowlist is used for pasted, stored, previewed and published article HTML. */
export function sanitizeArticleHtml(html: string): string {
  const doc = new DOMParser().parseFromString(html, 'text/html')
  function clean(parent: Element) {
    for (const node of Array.from(parent.children)) {
      if (['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'SVG', 'MATH', 'FORM', 'INPUT', 'BUTTON'].includes(node.tagName)) { node.remove(); continue }
      clean(node)
      if (!allowed.has(node.tagName)) { node.replaceWith(...Array.from(node.childNodes)); continue }
      const href = node.getAttribute('href') || '', src = node.getAttribute('src') || '', alt = node.getAttribute('alt') || ''
      const align = (node as HTMLElement).style.textAlign
      for (const attr of Array.from(node.attributes)) node.removeAttribute(attr.name)
      if (['left', 'center', 'right', 'justify'].includes(align)) node.setAttribute('style', `text-align: ${align}`)
      if (node.tagName === 'A' && safeArticleUrl(href)) { node.setAttribute('href', href); node.setAttribute('target', '_blank'); node.setAttribute('rel', 'noopener noreferrer') }
      if (node.tagName === 'IMG') {
        if (!safeArticleUrl(src, true)) { node.remove(); continue }
        node.setAttribute('src', src); node.setAttribute('alt', alt); node.setAttribute('loading', 'lazy')
      }
    }
  }
  clean(doc.body)
  return doc.body.innerHTML
}

export function articlePlainText(html: string): string {
  return new DOMParser().parseFromString(html, 'text/html').body.textContent?.replace(/\s+/g, ' ').trim() || ''
}
