package com.bluemoon.modules.community;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.donation.dto.CampaignRequest;
import com.bluemoon.modules.donation.dto.CampaignResponse;
import com.bluemoon.modules.donation.repository.DonationCampaignRepository;
import com.bluemoon.modules.donation.service.DonationCampaignService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommunityArticleService {
    public record ArticleRequest(
            @NotBlank @Pattern(regexp="[A-Za-z0-9-]{1,36}") String id, Long revision,
            @NotBlank @Size(max=200) String title, @NotBlank String category,
            @NotBlank String date, @NotBlank @Size(max=500) String summary,
            @NotBlank @Size(max=10000000) String content, @Size(max=3000000) String imageUrl,
            String imageLayout, @Size(max=64) String imagePosition, @Size(max=120) String author,
            @Size(max=250) String imageCaption, Boolean hidden, Long donationCampaignId,
            @Valid CampaignRequest newDonationCampaign) {}
    public record ArticleResponse(String id, long revision, String title, String category, String date,
            String summary, String content, String imageUrl, String imageLayout, String imagePosition,
            String author, String imageCaption, boolean hidden, String donationCampaignId,
            CampaignResponse donationCampaign) {}
    public record Visibility(@NotNull Boolean hidden, @NotNull Long revision) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final Set<String> CATEGORIES = Set.of("Thông báo", "Sự kiện", "Bảo trì", "Quyên góp");
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final DonationCampaignService donations;
    private final DonationCampaignRepository campaigns;

    public CommunityArticleService(JdbcTemplate jdbc, UserRepository users, DonationCampaignService donations,
            DonationCampaignRepository campaigns) {
        this.jdbc = jdbc; this.users = users; this.donations = donations; this.campaigns = campaigns;
    }

    private UserAccount actor(SessionUser actor, boolean write) {
        if (actor == null) throw error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Vui lòng đăng nhập");
        var current = (write ? users.findLockedById(actor.id()) : users.findById(actor.id()))
                .orElseThrow(() -> error(HttpStatus.FORBIDDEN, "FORBIDDEN", "Tài khoản không còn khả dụng"));
        if (!current.isActive() || current.getAuthVersion() != actor.authVersion()
                || write && current.getRole() != Role.ADMIN && current.getRole() != Role.STAFF)
            throw error(HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền quản lý bài viết");
        return current;
    }

    @Transactional(readOnly=true)
    public List<ArticleResponse> list(SessionUser actor, boolean includeHidden) {
        var user = actor(actor, false);
        boolean management = user.getRole() == Role.ADMIN || user.getRole() == Role.STAFF;
        return jdbc.queryForList("SELECT id FROM community_articles WHERE deleted=FALSE "
                + (includeHidden && management ? "" : "AND hidden=FALSE ")
                + "ORDER BY created_at DESC, id DESC", String.class).stream().map(this::read).toList();
    }

    @Transactional(readOnly=true)
    public ArticleResponse get(SessionUser actor, String id) {
        var user = actor(actor, false);
        var result = read(id);
        if (result.hidden() && user.getRole() == Role.RESIDENT) throw missing();
        return result;
    }

    private Long link(String id) {
        return jdbc.query("SELECT donation_campaign_id FROM donation_campaign_articles WHERE article_id=?",
                (rs, row) -> rs.getLong(1), id).stream().findFirst().orElse(null);
    }

    private ArticleResponse read(String id) {
        var rows = jdbc.query("SELECT * FROM community_articles WHERE id=? AND deleted=FALSE", (rs, row) -> {
            Long campaignId = link(id);
            var campaign = campaignId == null ? null : campaigns.findById(campaignId).map(CampaignResponse::from).orElse(null);
            return new ArticleResponse(id, rs.getLong("revision"), rs.getString("title"), rs.getString("category"),
                    rs.getDate("publication_date").toLocalDate().format(DATE), rs.getString("summary"), rs.getString("content"),
                    rs.getString("image_url"), rs.getString("image_layout"), rs.getString("image_position"),
                    rs.getString("author"), rs.getString("image_caption"), rs.getBoolean("hidden"),
                    campaignId == null ? null : campaignId.toString(), campaign);
        }, id);
        if (rows.isEmpty()) throw missing();
        return rows.get(0);
    }

    @Transactional
    public ArticleResponse create(SessionUser actor, ArticleRequest request) {
        var user = actor(actor, true);
        if (exists(request.id())) {
            var saved = read(request.id());
            // A retry after a lost response must not create a second campaign.
            if (saved.title().equals(request.title().strip()) && saved.content().equals(request.content())
                    && saved.summary().equals(request.summary().strip()) && saved.category().equals(request.category())
                    && saved.date().equals(request.date())
                    && java.util.Objects.equals(saved.imageUrl(),request.imageUrl())
                    && java.util.Objects.equals(saved.imageLayout(),request.imageLayout())
                    && java.util.Objects.equals(saved.imagePosition(),request.imagePosition())
                    && java.util.Objects.equals(saved.imageCaption(),request.imageCaption())
                    && saved.author().equals(request.author()==null || request.author().isBlank() ? user.getFullName() : request.author().strip())
                    && sameCampaign(saved,request)) return saved;
            throw error(HttpStatus.CONFLICT, "ARTICLE_EXISTS", "Mã bài viết đã được sử dụng. Nội dung nháp vẫn được giữ lại.");
        }
        save(actor, user, request, false, false);
        return read(request.id());
    }

    @Transactional
    public ArticleResponse update(SessionUser actor, String id, ArticleRequest request) {
        var user = actor(actor, true);
        if (!id.equals(request.id())) throw invalid("id", "Mã bài viết không khớp");
        lock(id, request.revision());
        save(actor, user, request, true, false);
        return read(id);
    }

    @Transactional
    public int importArticles(SessionUser actor, List<ArticleRequest> requests) {
        var user = actor(actor, true);
        if (requests.size() > 100) throw invalid("articles", "Chuyển tối đa 100 bài mỗi lần");
        int imported = 0;
        for (var request : requests) {
            if (exists(request.id())) {
                // A locally edited starter article can replace its untouched initial copy once.
                boolean initial = jdbc.query("SELECT created_by IS NULL AND revision=0 AND deleted=FALSE FROM community_articles WHERE id=? FOR UPDATE",(rs,row)->rs.getBoolean(1),request.id()).stream().findFirst().orElse(false);
                if (initial) {
                    save(actor,user,request,true,true);
                    jdbc.update("UPDATE community_articles SET hidden=? WHERE id=?",Boolean.TRUE.equals(request.hidden()),request.id());
                    imported++;
                }
                continue; // An old browser must never overwrite edits or restore deleted articles.
            }
            save(actor, user, request, false, true);
            imported++;
        }
        return imported;
    }

    private boolean exists(String id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM community_articles WHERE id=?", Long.class, id) > 0;
    }
    private boolean sameCampaign(ArticleResponse saved,ArticleRequest request) {
        if (request.newDonationCampaign()!=null) {
            var campaign=saved.donationCampaign();
            var proposed=request.newDonationCampaign();
            return campaign!=null && campaign.name().equals(proposed.name().strip()) && campaign.purpose().equals(proposed.purpose().strip())
                && campaign.startsOn().equals(proposed.startsOn()) && campaign.endsOn().equals(proposed.endsOn());
        }
        return java.util.Objects.equals(saved.donationCampaignId(),request.donationCampaignId()==null ? null : request.donationCampaignId().toString());
    }

    private void save(SessionUser actor, UserAccount user, ArticleRequest r, boolean update, boolean importing) {
        if (!CATEGORIES.contains(r.category())) throw invalid("category", "Chuyên mục không hợp lệ");
        LocalDate date;
        try { date = LocalDate.parse(r.date(), DATE); } catch (Exception ex) { throw invalid("date", "Ngày đăng không hợp lệ"); }
        if (r.imageLayout() != null && !Set.of("top", "left", "right").contains(r.imageLayout())) throw invalid("imageLayout", "Bố cục ảnh không hợp lệ");
        Long previous = link(r.id());
        Long next = r.donationCampaignId();
        if (r.newDonationCampaign() != null && next != null) throw invalid("donationCampaignId", "Chọn đợt đã có hoặc tạo mới");
        if (importing) next = previous; // Import content only; never create financial records from browser storage.
        else if ("Quyên góp".equals(r.category())) {
            if (r.newDonationCampaign() != null) {
                if (previous != null && hasContributions(previous)) throw linked();
                next = Long.valueOf(donations.create(actor, r.newDonationCampaign()).id());
            }
            if (next == null) throw invalid("donationCampaignId", "Vui lòng chọn đợt quyên góp hoặc tạo đợt mới");
            if (!campaigns.existsById(next)) throw invalid("donationCampaignId", "Không tìm thấy đợt quyên góp");
        } else {
            if (next != null || r.newDonationCampaign() != null) throw invalid("donationCampaignId", "Chỉ bài quyên góp được liên kết đợt đóng góp");
        }
        if (previous != null && !previous.equals(next) && hasContributions(previous)) throw linked();
        String author = r.author() == null || r.author().isBlank() ? user.getFullName() : r.author().strip();
        if (update) {
            jdbc.update("""
                    UPDATE community_articles SET title=?,category=?,publication_date=?,summary=?,content=?,image_url=?,
                    image_layout=?,image_position=?,author=?,image_caption=?,created_by=COALESCE(created_by,?),revision=revision+1,updated_at=UTC_TIMESTAMP(6) WHERE id=?
                    """, r.title().strip(),r.category(),date,r.summary().strip(),r.content(),r.imageUrl(),r.imageLayout(),r.imagePosition(),author,r.imageCaption(),user.getId(),r.id());
        } else {
            jdbc.update("""
                    INSERT INTO community_articles(id,title,category,publication_date,summary,content,image_url,image_layout,
                    image_position,author,image_caption,hidden,created_by) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """, r.id(),r.title().strip(),r.category(),date,r.summary().strip(),r.content(),r.imageUrl(),r.imageLayout(),r.imagePosition(),author,r.imageCaption(),Boolean.TRUE.equals(r.hidden()),user.getId());
        }
        if (next != null) jdbc.update("INSERT INTO donation_campaign_articles(article_id,donation_campaign_id) VALUES (?,?) ON DUPLICATE KEY UPDATE donation_campaign_id=VALUES(donation_campaign_id)",r.id(),next);
        else jdbc.update("DELETE FROM donation_campaign_articles WHERE article_id=?",r.id());
    }

    private boolean hasContributions(Long campaign) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM receipts WHERE donation_campaign_id=?",Long.class,campaign) > 0;
    }
    private void lock(String id, Long revision) {
        var rows = jdbc.queryForList("SELECT revision FROM community_articles WHERE id=? AND deleted=FALSE FOR UPDATE", Long.class,id);
        if (rows.isEmpty()) throw missing();
        if (revision == null || !revision.equals(rows.get(0))) throw error(HttpStatus.CONFLICT,"ARTICLE_CHANGED","Bài viết đã được thay đổi. Hãy tải lại trước khi lưu; bản nháp của bạn vẫn được giữ lại.");
    }
    @Transactional
    public ArticleResponse visibility(SessionUser actor, String id, Visibility request) {
        actor(actor,true); lock(id,request.revision());
        jdbc.update("UPDATE community_articles SET hidden=?,revision=revision+1,updated_at=UTC_TIMESTAMP(6) WHERE id=?",request.hidden(),id);
        return read(id);
    }
    @Transactional
    public void delete(SessionUser actor,String id,Long revision) {
        actor(actor,true);lock(id,revision);
        jdbc.update("UPDATE community_articles SET deleted=TRUE,hidden=TRUE,revision=revision+1,updated_at=UTC_TIMESTAMP(6) WHERE id=?",id);
    }
    private static BusinessException missing() { return error(HttpStatus.NOT_FOUND,"ARTICLE_NOT_FOUND","Không tìm thấy bài viết"); }
    private static BusinessException linked() { return error(HttpStatus.CONFLICT,"CAMPAIGN_HAS_CONTRIBUTIONS","Đợt quyên góp đã có đóng góp. Giữ nguyên liên kết để bảo toàn lịch sử thu tiền."); }
    private static BusinessException invalid(String field,String message) { return new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,"VALIDATION_ERROR",message,Map.of(field,message)); }
    private static BusinessException error(HttpStatus status,String code,String message) { return new BusinessException(status,code,message,Map.of()); }
}
