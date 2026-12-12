package com.bluemoon;

import com.bluemoon.modules.community.CommunityArticleService;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
@Transactional
class CommunityArticleIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired CommunityArticleService articles;
    @Autowired PlatformTransactionManager transactions;
    MockHttpSession admin,staff,resident;
    String prefix;
    LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @BeforeEach void setup() throws Exception {
        prefix="ART"+UUID.randomUUID().toString().replace("-","").substring(0,12);
        admin=login("test_admin","Admin-Test-Only-2026");
        staff=login("test_staff","Staff-Test-Only-2026");
        users.saveAndFlush(new UserAccount(prefix,encoder.encode("secret123"),"Cư dân",Role.RESIDENT));
        resident=login(prefix,"secret123");
    }
    MockHttpSession login(String name,String password) throws Exception {
        var result=mvc.perform(get("/api/auth/csrf")).andReturn();
        var session=(MockHttpSession)result.getRequest().getSession();
        write(session,post("/api/auth/login"),Map.of("username",name,"password",password)).andExpect(status().isOk());
        return session;
    }
    ResultActions write(MockHttpSession session,MockHttpServletRequestBuilder request,Object body) throws Exception {
        var csrf=mapper.readTree(mvc.perform(get("/api/auth/csrf").session(session)).andReturn().getResponse().getContentAsByteArray());
        return mvc.perform(request.session(session).header(csrf.path("headerName").asText(),csrf.path("token").asText())
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)));
    }
    JsonNode json(ResultActions response) throws Exception { return mapper.readTree(response.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()); }
    Map<String,Object> article() {
        var body=new HashMap<String,Object>();
        body.put("id",UUID.randomUUID().toString());body.put("title",prefix+" Tin cộng đồng");body.put("category","Quyên góp");
        body.put("date",today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));body.put("summary","Cùng sẻ chia với cộng đồng");
        body.put("content","<h2>Chung tay</h2><p>Ủng hộ hoạt động cộng đồng.</p>");
        body.put("imageUrl","data:image/png;base64,aGVsbG8=");body.put("imageCaption","Cộng đồng cư dân");
        return body;
    }
    Map<String,Object> campaign() { return Map.of("name",prefix+" Quỹ cộng đồng","purpose","Hỗ trợ gia đình khó khăn","startsOn",today.toString(),"endsOn",today.plusDays(30).toString()); }

    @Test void linksExistingCampaignAndSharesEditsVisibilityAndDeletionAcrossSessions() throws Exception {
        long campaign=json(write(admin,post("/api/donation-campaigns"),campaign())).path("id").asLong();
        var body=article();body.put("donationCampaignId",campaign);
        var created=json(write(admin,post("/api/community-articles"),body));
        String id=created.path("id").asText();
        mvc.perform(get("/api/community-articles/"+id).session(resident)).andExpect(status().isOk())
                .andExpect(jsonPath("$.donationCampaignId").value(String.valueOf(campaign))).andExpect(jsonPath("$.imageCaption").value("Cộng đồng cư dân"));
        body.put("revision",0);body.put("title",prefix+" Đã cập nhật");
        json(write(staff,put("/api/community-articles/"+id),body));
        write(admin,put("/api/community-articles/"+id),body).andExpect(status().isConflict());
        json(write(admin,patch("/api/community-articles/"+id+"/visibility"),Map.of("hidden",true,"revision",1)));
        mvc.perform(get("/api/community-articles/"+id).session(resident)).andExpect(status().isNotFound());
        mvc.perform(get("/api/community-articles/"+id+"/donations").session(resident)).andExpect(status().isNotFound());
        var visible=mapper.readTree(mvc.perform(get("/api/community-articles?includeHidden=true").session(resident)).andReturn().getResponse().getContentAsByteArray());
        assertThat(visible.findValuesAsText("id")).doesNotContain(id);
        json(write(admin,patch("/api/community-articles/"+id+"/visibility"),Map.of("hidden",false,"revision",2)));
        mvc.perform(get("/api/community-articles/"+id).session(resident)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value(prefix+" Đã cập nhật"));
        write(admin,delete("/api/community-articles/"+id).param("revision","3"),Map.of()).andExpect(status().isNoContent());
        mvc.perform(get("/api/community-articles/"+id).session(admin)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM donation_campaigns WHERE id=?",Long.class,campaign)).isEqualTo(1L);
    }

    @Test void createsOneCampaignOnRetryAndRejectsResidentWritesAndMissingCampaigns() throws Exception {
        var body=article();body.put("newDonationCampaign",campaign());
        write(resident,post("/api/community-articles"),body).andExpect(status().isForbidden());
        var first=json(write(admin,post("/api/community-articles"),body));
        var retry=json(write(admin,post("/api/community-articles"),body));
        assertThat(retry.path("donationCampaignId").asText()).isEqualTo(first.path("donationCampaignId").asText());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM donation_campaigns WHERE name=?",Long.class,prefix+" Quỹ cộng đồng")).isEqualTo(1L);
        var invalid=article();invalid.put("donationCampaignId",Long.MAX_VALUE);
        write(admin,post("/api/community-articles"),invalid).andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM community_articles WHERE id=?",Long.class,invalid.get("id"))).isZero();
    }

    @Test void rollsBackArticleAndNewCampaignTogether() {
        var body=article();body.put("newDonationCampaign",campaign());
        var actor=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        var tx=new TransactionTemplate(transactions);
        tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        assertThatThrownBy(() -> tx.execute(status -> {
            articles.create(actor,mapper.convertValue(body,CommunityArticleService.ArticleRequest.class));
            throw new IllegalStateException("Simulated interrupted transaction");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM community_articles WHERE id=?",Long.class,body.get("id"))).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM donation_campaigns WHERE name=?",Long.class,prefix+" Quỹ cộng đồng")).isZero();
    }

    @Test void importsBrowserArticleOnceAndRetainsLegacyDonationLinkWithoutRestoringDeletedArticles() throws Exception {
        long campaign=json(write(admin,post("/api/donation-campaigns"),campaign())).path("id").asLong();
        var body=article();String id=body.get("id").toString();body.put("hidden",true);
        jdbc.update("INSERT INTO donation_campaign_articles(article_id,donation_campaign_id) VALUES (?,?)",id,campaign);
        json(write(admin,post("/api/community-articles/import"),List.of(body))).path("imported").asInt();
        var saved=mapper.readTree(mvc.perform(get("/api/community-articles/"+id).session(admin)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(saved.path("donationCampaignId").asText()).isEqualTo(String.valueOf(campaign));
        assertThat(saved.path("hidden").asBoolean()).isTrue();
        body.put("title","Old browser must not overwrite");
        assertThat(json(write(admin,post("/api/community-articles/import"),List.of(body))).path("imported").asInt()).isZero();
        write(admin,delete("/api/community-articles/"+id).param("revision","0"),Map.of()).andExpect(status().isNoContent());
        assertThat(json(write(admin,post("/api/community-articles/import"),List.of(body))).path("imported").asInt()).isZero();
        mvc.perform(get("/api/community-articles/"+id).session(admin)).andExpect(status().isNotFound());
    }

    @Test void preservesReceiptsAndSharedCampaignHistoryWhenEditingOrDeletingArticle() throws Exception {
        long campaign=json(write(admin,post("/api/donation-campaigns"),campaign())).path("id").asLong();
        long apartment=mapper.readTree(write(admin,post("/api/apartments"),Map.of("code",prefix+"A","floor",1,"area",70)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray()).path("id").asLong();
        var intake=write(admin,post("/api/household-intake"),Map.of("apartmentId",apartment,"moveInDate",today.minusDays(1).toString(),
            "account",Map.of("username",prefix+"h","password","secret123","email",prefix+"@example.test"),
            "representative",Map.of("fullName","Nguyễn Văn An","birthDate","1985-01-01","gender","MALE","identityNumber",String.format("%012d",System.currentTimeMillis()%999999999999L)),"members",List.of()));
        var household=mapper.readTree(intake.andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray());
        json(write(admin,post("/api/donation-campaigns/"+campaign+"/donations"),Map.of("householdId",household.path("id").asLong(),"amount",500000,"paymentMethod","CASH","note","Ủng hộ cộng đồng")));
        var first=article();first.put("donationCampaignId",campaign);
        var saved=json(write(admin,post("/api/community-articles"),first));
        var second=article();second.put("donationCampaignId",campaign);
        var other=json(write(admin,post("/api/community-articles"),second));
        mvc.perform(get("/api/community-articles/"+other.path("id").asText()+"/donations").session(resident)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].amount").value(500000));
        first.remove("donationCampaignId");first.put("newDonationCampaign",Map.of("name",prefix+" Cannot detach","purpose","Hỗ trợ cộng đồng","startsOn",today.toString(),"endsOn",today.plusDays(1).toString()));first.put("revision",0);
        write(admin,put("/api/community-articles/"+saved.path("id").asText()),first).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM donation_campaigns WHERE name=?",Long.class,prefix+" Cannot detach")).isZero();
        write(admin,delete("/api/community-articles/"+saved.path("id").asText()).param("revision","0"),Map.of()).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM receipts WHERE donation_campaign_id=?",Long.class,campaign)).isEqualTo(1L);
        mvc.perform(get("/api/community-articles/"+other.path("id").asText()+"/donations").session(resident)).andExpect(status().isOk()).andExpect(jsonPath("$[0].amount").value(500000));
    }
}
