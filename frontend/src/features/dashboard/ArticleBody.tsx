import type { CommunityAnnouncement } from './CommunityEventsSection'
import { articlePlainText, safeArticleUrl, sanitizeArticleHtml } from './articleContent'
import './article.css'

export function ArticleBody({ article }: { article: CommunityAnnouncement }) {
  const minutes = Math.max(1, Math.ceil(articlePlainText(article.content).split(/\s+/).length / 200))
  return <div className="article-reading">
    <div className="article-kicker">{article.category}</div>
    <h1>{article.title}</h1>
    <div className="article-byline"><strong>{article.author || 'Ban quản lý BlueMoon'}</strong><span>{article.date}</span><span>{minutes} phút đọc</span></div>
    <p className="article-lead">{article.summary}</p>
    {article.imageUrl && safeArticleUrl(article.imageUrl, true) && <figure className="article-cover">
      <img src={article.imageUrl} alt={article.imageCaption || article.title} style={{ objectPosition: article.imagePosition || '50% 50%' }} />
      {article.imageCaption && <figcaption>{article.imageCaption}</figcaption>}
    </figure>}
    <div className="article-prose" dangerouslySetInnerHTML={{ __html: sanitizeArticleHtml(article.content) }} />
  </div>
}
