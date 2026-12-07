import { Link } from 'react-router'
import { AppIcon, type IconName } from '../components/ui/AppIcon'
import './introduction.css'

const features: { icon: IconName; title: string; description: string }[] = [
  { icon: 'building', title: 'Căn hộ & cư dân', description: 'Quản lý thông tin căn hộ, hộ gia đình và nhân khẩu. Theo dõi đăng ký và biến động cư trú trong cùng một hệ thống.' },
  { icon: 'invoice', title: 'Khoản phí & hóa đơn', description: 'Tổ chức các đợt thu, tra cứu hóa đơn và thanh toán bằng mã QR. Theo dõi phiếu thu và tình hình thu phí rõ ràng.' },
  { icon: 'news', title: 'Tin tức & cộng đồng', description: 'Cập nhật thông báo từ ban quản lý, theo dõi hoạt động chung và các đợt quyên góp của cộng đồng cư dân.' },
]

export function IntroductionPage() {
  return <main className="bm-introduction">
    <header className="bm-intro-nav">
      <Link className="bm-intro-brand" to="/" aria-label="BlueMoon — Trang giới thiệu"><span><AppIcon name="building" /></span>BlueMoon</Link>
      <Link className="bm-intro-login" to="/login">Đăng nhập <AppIcon name="next" /></Link>
    </header>

    <section className="bm-intro-hero" aria-labelledby="intro-title">
      <div>
        <p className="bm-intro-eyebrow">KHÔNG GIAN SỐ CHO CHUNG CƯ</p>
        <h1 id="intro-title">Kết nối cư dân.<br /><span>Vun đắp tổ ấm.</span></h1>
        <p className="bm-intro-description">BlueMoon đồng hành cùng ban quản lý và cư dân, giúp việc quản lý chung cư và theo dõi các khoản thu trở nên thuận tiện, rõ ràng hơn mỗi ngày.</p>
        <div className="bm-intro-actions"><Link className="bm-intro-primary" to="/login">Đăng nhập hệ thống <AppIcon name="next" /></Link><a href="#intro-features">Khám phá BlueMoon <AppIcon name="chevronDown" /></a></div>
      </div>
      <div className="bm-intro-visual" aria-hidden="true">
        <div className="bm-intro-orbit" />
        <div className="bm-intro-building"><AppIcon name="building" /><span>BlueMoon</span><small>Nơi cộng đồng được kết nối</small></div>
        <div className="bm-intro-note bm-intro-note--top"><AppIcon name="people" /><span>Cộng đồng gắn kết</span></div>
        <div className="bm-intro-note bm-intro-note--bottom"><AppIcon name="approve" /><span>Quản lý thuận tiện</span></div>
      </div>
    </section>

    <section id="intro-features" className="bm-intro-features" aria-labelledby="features-title">
      <p className="bm-intro-eyebrow">ĐỒNG HÀNH CÙNG CUỘC SỐNG CHUNG CƯ</p>
      <h2 id="features-title">Những việc thường ngày, trong một nền tảng.</h2>
      <div className="bm-intro-cards">{features.map(feature => <article key={feature.title}><span className="bm-intro-feature-icon"><AppIcon name={feature.icon} /></span><h3>{feature.title}</h3><p>{feature.description}</p></article>)}</div>
    </section>

    <section className="bm-intro-audience" aria-label="Dành cho ban quản lý và cư dân">
      <div><p className="bm-intro-eyebrow">DÀNH CHO BAN QUẢN LÝ</p><h2>Nắm bắt công việc, quản lý tập trung.</h2><p>Tra cứu hồ sơ cư dân, xử lý yêu cầu nhân khẩu và theo dõi các khoản thu để hỗ trợ cư dân kịp thời.</p></div>
      <div><p className="bm-intro-eyebrow">DÀNH CHO CƯ DÂN</p><h2>Chủ động thông tin về ngôi nhà của bạn.</h2><p>Xem thông tin hộ gia đình, gửi yêu cầu cập nhật, tra cứu hóa đơn và theo dõi tin tức ngay trên tài khoản của mình.</p></div>
    </section>
    <footer className="bm-intro-footer"><strong>BlueMoon</strong><span>Cùng xây dựng một cộng đồng sống tốt hơn.</span><Link to="/login">Đăng nhập <AppIcon name="next" /></Link></footer>
  </main>
}
