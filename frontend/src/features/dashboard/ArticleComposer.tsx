import { SelectControl } from '../../components/ui/SelectControl'
import { useEffect, useRef, useState } from 'react'
import { Bold, Italic, Underline, List, ListOrdered, Quote, Link as LinkIcon, ImagePlus, Undo2, Redo2, AlignLeft, AlignCenter, AlignJustify, Eye, Send, FileText, X } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Modal, ConfirmDialog } from '../../components/ui/Modal'
import type { CommunityAnnouncement } from './CommunityEventsSection'
import { ArticleBody } from './ArticleBody'
import { articlePlainText, escapeArticleText, sanitizeArticleHtml, safeArticleUrl } from './articleContent'
import './article.css'

const DRAFT_KEY = 'bluemoon_article_draft_v1'
const categories: CommunityAnnouncement['category'][] = ['Thông báo', 'Sự kiện', 'Bảo trì', 'Quyên góp']
type Draft = { title: string; summary: string; content: string; category: CommunityAnnouncement['category']; date: string; author: string; imageUrl: string; imageCaption: string }
function today() { return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date()) }
function emptyDraft(author: string): Draft { return { title: '', summary: '', content: '', category: 'Thông báo', date: today(), author, imageUrl: '', imageCaption: '' } }
function loadDraft(author: string): Draft {
  try {
    const parsed = JSON.parse(localStorage.getItem(DRAFT_KEY) || 'null')
    if (parsed && typeof parsed === 'object') {
      const result = emptyDraft(author)
      for (const key of Object.keys(result) as (keyof Draft)[]) if (typeof parsed[key] === 'string') Object.assign(result, { [key]: parsed[key] })
      if (!categories.includes(result.category)) result.category = 'Thông báo'
      result.content = sanitizeArticleHtml(result.content)
      if (result.imageUrl && !safeArticleUrl(result.imageUrl, true)) result.imageUrl = ''
      return result
    }
  } catch { /* A damaged draft must not prevent writing a new article. */ }
  return emptyDraft(author)
}

export function ArticleComposer({ author, onPublish }: { author: string; onPublish: (article: CommunityAnnouncement) => void }) {
  const [draft, setDraft] = useState(() => loadDraft(author))
  const editor = useRef<HTMLDivElement>(null), selection = useRef<Range | null>(null)
  const initialHtml = useRef(draft.content)
  const [preview, setPreview] = useState(false), [discard, setDiscard] = useState(false)
  const [linkOpen, setLinkOpen] = useState(false), [link, setLink] = useState(''), [linkError, setLinkError] = useState('')
  const [error, setError] = useState(''), [saved, setSaved] = useState(''), [uploading, setUploading] = useState(false)
  const fileInput = useRef<HTMLInputElement>(null), coverInput = useRef<HTMLInputElement>(null)
  const hasContent = Boolean(draft.title || draft.summary || articlePlainText(draft.content) || draft.imageUrl)
  useEffect(() => { if (editor.current) editor.current.innerHTML = initialHtml.current }, [])
  useEffect(() => {
    if (!hasContent) return
    setSaved('Đang lưu nháp…')
    const timer = window.setTimeout(() => {
      try { localStorage.setItem(DRAFT_KEY, JSON.stringify({ ...draft, content: sanitizeArticleHtml(draft.content) })); setSaved('Đã lưu nháp trong trình duyệt này') }
      catch { setSaved('Chưa lưu được nháp. Bộ nhớ trình duyệt có thể đã đầy.'); }
    }, 600)
    return () => window.clearTimeout(timer)
  }, [draft, hasContent])
  useEffect(() => {
    function warn(event: BeforeUnloadEvent) { if (hasContent) { event.preventDefault(); event.returnValue = '' } }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [hasContent])
  function field<K extends keyof Draft>(key: K, value: Draft[K]) { setDraft(current => ({ ...current, [key]: value })) }
  function rememberSelection() {
    const current = window.getSelection()
    if (current?.rangeCount && editor.current?.contains(current.getRangeAt(0).commonAncestorContainer)) selection.current = current.getRangeAt(0).cloneRange()
  }
  function command(name: string, value?: string) {
    if (!editor.current) return
    editor.current.focus()
    const current = window.getSelection()
    if (selection.current && editor.current.contains(selection.current.commonAncestorContainer)) { current?.removeAllRanges(); current?.addRange(selection.current) }
    else { const range = document.createRange(); range.selectNodeContents(editor.current); range.collapse(false); current?.removeAllRanges(); current?.addRange(range) }
    document.execCommand(name, false, value)
    field('content', editor.current.innerHTML); rememberSelection()
  }
  async function upload(file: File | undefined, cover: boolean) {
    if (!file) return
    if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) { setError('Chọn ảnh JPG, PNG, WebP hoặc GIF.'); return }
    if (file.size > 2 * 1024 * 1024) { setError('Ảnh tối đa 2 MB. Vui lòng chọn ảnh nhỏ hơn.'); return }
    setUploading(true); setError('')
    try {
      const source = await new Promise<string>((resolve, reject) => { const reader = new FileReader(); reader.onload = () => resolve(String(reader.result)); reader.onerror = () => reject(new Error('Không đọc được ảnh.')); reader.readAsDataURL(file) })
      if (cover) field('imageUrl', source)
      else command('insertHTML', `<figure><img src="${source}" alt="Ảnh minh họa"><figcaption>Chú thích ảnh</figcaption></figure><p><br></p>`)
    } catch { setError('Không tải được ảnh. Hãy thử lại.'); }
    finally { setUploading(false) }
  }
  function clear() {
    setDraft(emptyDraft(author)); if (editor.current) editor.current.innerHTML = ''; selection.current = null
    try { localStorage.removeItem(DRAFT_KEY) } catch { /* The editor can still be reset. */ }
    setSaved(''); setError('')
  }
  const article: CommunityAnnouncement = {
    id: 'preview', title: draft.title || 'Tiêu đề bài viết', summary: draft.summary, content: sanitizeArticleHtml(draft.content),
    category: draft.category, date: draft.date ? draft.date.split('-').reverse().join('/') : '', author: draft.author,
    imageUrl: draft.imageUrl || undefined, imageCaption: draft.imageCaption, imageLayout: 'top', imagePosition: '50% 50%',
  }
  const words = articlePlainText(draft.content).split(/\s+/).filter(Boolean).length
  return <>
    <form className="article-composer" onSubmit={event => {
      event.preventDefault(); setError('')
      if (!draft.title.trim() || !draft.summary.trim() || !articlePlainText(draft.content)) { setError('Nhập tiêu đề, đoạn mở đầu và nội dung bài viết trước khi đăng.'); return }
      try {
        // Avoid storing the same image twice in the browser's limited storage during publication.
        localStorage.removeItem(DRAFT_KEY)
        onPublish({ ...article, id: crypto.randomUUID(), title: draft.title.trim(), summary: draft.summary.trim(), author: draft.author.trim() || author }); clear()
      }
      catch {
        try { localStorage.setItem(DRAFT_KEY, JSON.stringify(draft)) } catch { /* Keep the full draft in the editor even when storage is full. */ }
        setError('Chưa đăng được bài viết vì bộ nhớ trình duyệt không khả dụng hoặc đã đầy. Nội dung của bạn vẫn được giữ lại; hãy giảm số lượng hoặc kích thước ảnh rồi thử lại.');
      }
    }}>
      <header className="article-composer-heading"><div><span className="article-kicker"><FileText size={15} /> BÀI VIẾT MỚI</span><h2>Soạn bài viết</h2><p>Chia sẻ một câu chuyện, thông tin hoặc hoạt động của cộng đồng.</p></div><span className="article-draft-badge">Bản nháp</span></header>
      <div className="article-composer-grid">
        <div className="article-writing-column">
          <label className="article-field" htmlFor="article-title"><span>Tiêu đề bài viết <span aria-hidden="true">*</span></span><input id="article-title" className="article-title-input" maxLength={200} required placeholder="Một tiêu đề rõ ràng, thu hút người đọc…" value={draft.title} onChange={event => field('title', event.target.value)} /></label>
          <label className="article-field" htmlFor="article-summary"><span>Đoạn mở đầu <span aria-hidden="true">*</span><small>{draft.summary.length}/500</small></span><textarea id="article-summary" rows={3} maxLength={500} required placeholder="Tóm tắt những thông tin nổi bật trong 2–3 câu. Đoạn này cũng xuất hiện trên thẻ tin tức." value={draft.summary} onChange={event => field('summary', event.target.value)} /></label>
          <div className="article-field"><span id="article-editor-label">Nội dung bài viết <span aria-hidden="true">*</span></span>
            <div className="article-editor-frame">
              <div className="article-toolbar" role="toolbar" aria-label="Định dạng bài viết">
                <SelectControl aria-label="Kiểu đoạn văn" defaultValue="p" onMouseDown={rememberSelection} onChange={event => command('formatBlock', event.target.value)}><option value="p">Đoạn văn</option><option value="h2">Đề mục lớn</option><option value="h3">Đề mục nhỏ</option></SelectControl>
                {([['bold', 'In đậm', Bold], ['italic', 'In nghiêng', Italic], ['underline', 'Gạch chân', Underline], ['insertUnorderedList', 'Danh sách dấu đầu dòng', List], ['insertOrderedList', 'Danh sách đánh số', ListOrdered], ['justifyLeft', 'Căn trái', AlignLeft], ['justifyCenter', 'Căn giữa', AlignCenter], ['justifyFull', 'Căn đều', AlignJustify]] as const).map(([name, label, Icon]) => <button key={name} type="button" title={label} aria-label={label} onMouseDown={event => event.preventDefault()} onClick={() => command(name)}><Icon size={17} /></button>)}
                <button type="button" title="Trích dẫn" aria-label="Trích dẫn" onMouseDown={event => event.preventDefault()} onClick={() => command('formatBlock', 'blockquote')}><Quote size={17} /></button>
                <button type="button" title="Chèn liên kết" aria-label="Chèn liên kết" onMouseDown={event => event.preventDefault()} onClick={() => { rememberSelection(); setLink(''); setLinkError(''); setLinkOpen(true) }}><LinkIcon size={17} /></button>
                <button type="button" title="Chèn ảnh vào nội dung" aria-label="Chèn ảnh vào nội dung" disabled={uploading} onMouseDown={event => event.preventDefault()} onClick={() => { rememberSelection(); fileInput.current?.click() }}><ImagePlus size={17} /></button>
                <button type="button" title="Hoàn tác" aria-label="Hoàn tác" onMouseDown={event => event.preventDefault()} onClick={() => command('undo')}><Undo2 size={17} /></button>
                <button type="button" title="Làm lại" aria-label="Làm lại" onMouseDown={event => event.preventDefault()} onClick={() => command('redo')}><Redo2 size={17} /></button>
              </div>
              <div ref={editor} contentEditable suppressContentEditableWarning role="textbox" aria-multiline="true" aria-labelledby="article-editor-label" className="article-editor article-prose" data-placeholder="Bắt đầu câu chuyện của bạn tại đây..." onInput={event => field('content', event.currentTarget.innerHTML)} onKeyUp={rememberSelection} onMouseUp={rememberSelection} onBlur={rememberSelection} onPaste={event => {
                event.preventDefault(); rememberSelection()
                const html = event.clipboardData.getData('text/html'), text = event.clipboardData.getData('text/plain')
                command('insertHTML', html ? sanitizeArticleHtml(html) : escapeArticleText(text).replace(/\n/g, '<br>'))
              }} />
              <div className="article-editor-status"><span>{words.toLocaleString('vi-VN')} từ · {Math.max(1, Math.ceil(words / 200))} phút đọc</span><span>Hỗ trợ dán nội dung đã định dạng</span></div>
            </div>
          </div>
        </div>
        <aside className="article-settings" aria-label="Thông tin bài viết">
          <h3>Thông tin bài viết</h3>
          <label className="article-field" htmlFor="article-category"><span>Chuyên mục</span><SelectControl id="article-category" value={draft.category} onChange={event => field('category', event.target.value as Draft['category'])}>{categories.map(category => <option key={category}>{category}</option>)}</SelectControl></label>
          <label className="article-field" htmlFor="article-date"><span>Ngày đăng</span><input id="article-date" type="date" required value={draft.date} onChange={event => field('date', event.target.value)} /></label>
          <label className="article-field" htmlFor="article-author"><span>Tác giả</span><input id="article-author" maxLength={120} value={draft.author} onChange={event => field('author', event.target.value)} /></label>
          <div className="article-field"><span>Ảnh bìa</span>{draft.imageUrl ? <div className="article-cover-edit"><img src={draft.imageUrl} alt="Ảnh bìa bài viết" /><button type="button" aria-label="Xóa ảnh bìa" onClick={() => field('imageUrl', '')}><X size={16} /></button></div> : <button type="button" className="article-cover-upload" disabled={uploading} onClick={() => coverInput.current?.click()}><ImagePlus size={26} /><strong>Thêm ảnh bìa</strong><span>JPG, PNG, WebP, GIF · tối đa 2 MB</span></button>}
            {draft.imageUrl && <Button variant="secondary" disabled={uploading} onClick={() => coverInput.current?.click()}>Đổi ảnh bìa</Button>}
          </div>
          {draft.imageUrl && <label className="article-field" htmlFor="article-caption"><span>Chú thích ảnh bìa</span><input id="article-caption" placeholder="Mô tả ảnh hoặc ghi nguồn ảnh" maxLength={250} value={draft.imageCaption} onChange={event => field('imageCaption', event.target.value)} /></label>}
          <p className="article-settings-note">Ảnh bìa xuất hiện trên thẻ tin và đầu bài viết. Dùng nút ảnh trên thanh công cụ để chèn thêm ảnh giữa các đoạn.</p>
        </aside>
      </div>
      <input ref={fileInput} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden aria-label="Chọn ảnh minh họa" onChange={event => { void upload(event.target.files?.[0], false); event.target.value = '' }} />
      <input ref={coverInput} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden aria-label="Chọn ảnh bìa" onChange={event => { void upload(event.target.files?.[0], true); event.target.value = '' }} />
      {error && <p className="article-error" role="alert">{error}</p>}
      <footer className="article-composer-footer"><span role="status">{uploading ? 'Đang tải ảnh…' : saved || 'Bản nháp được lưu tự động khi bạn viết.'}</span><div><Button variant="ghost" disabled={!hasContent || uploading} onClick={() => setDiscard(true)}>Xóa nháp</Button><Button variant="secondary" onClick={() => setPreview(true)}><Eye size={17} /> Xem trước bài viết</Button><Button type="submit" disabled={uploading}><Send size={17} /> Đăng bài viết</Button></div></footer>
    </form>
    {preview && <Modal open title="Xem trước bài viết" onClose={() => setPreview(false)}><ArticleBody article={article} /><div className="ui-modal-actions"><Button variant="secondary" onClick={() => setPreview(false)}>Tiếp tục chỉnh sửa</Button></div></Modal>}
    {discard && <ConfirmDialog open title="Xóa bản nháp?" description="Tiêu đề, nội dung và ảnh đang soạn sẽ được xóa. Các bài đã đăng vẫn được giữ lại." confirmLabel="Xóa nháp" danger onClose={() => setDiscard(false)} onConfirm={clear} />}
    {linkOpen && <Modal open title="Chèn liên kết" onClose={() => setLinkOpen(false)}><label className="article-field" htmlFor="article-link"><span>Địa chỉ liên kết</span><input id="article-link" type="url" placeholder="https://…" value={link} onChange={event => setLink(event.target.value)} /></label>{linkError && <p className="article-error" role="alert">{linkError}</p>}<div className="ui-modal-actions"><Button variant="secondary" onClick={() => setLinkOpen(false)}>Hủy</Button><Button onClick={() => {
      const value = link.trim(); if (!safeArticleUrl(value)) { setLinkError('Nhập liên kết bắt đầu bằng https://, http:// hoặc mailto:.'); return }
      setLinkOpen(false)
      // Wait for the dialog to restore editor focus before restoring the saved selection.
      window.setTimeout(() => { if (selection.current && !selection.current.collapsed) command('createLink', value); else command('insertHTML', `<a href="${escapeArticleText(value)}" target="_blank" rel="noopener noreferrer">${escapeArticleText(value)}</a>`) }, 0)
    }}>Chèn liên kết</Button></div></Modal>}
  </>
}
