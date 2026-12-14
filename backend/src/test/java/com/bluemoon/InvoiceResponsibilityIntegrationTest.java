package com.bluemoon;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.apartment.repository.ApartmentRepository;
import com.bluemoon.modules.household.dto.*;
import com.bluemoon.modules.household.service.HouseholdService;
import com.bluemoon.modules.invoice.service.InvoiceResponsibilityService;
import com.bluemoon.modules.resident.entity.Gender;
import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.security.SessionUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
@Transactional
class InvoiceResponsibilityIntegrationTest {
    private static final AtomicLong IDS=new AtomicLong(880000000000L);
    @Autowired InvoiceResponsibilityService resolver;
    @Autowired HouseholdService households;
    @Autowired ApartmentRepository apartments;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired com.bluemoon.modules.household.service.ResidenceEffectiveTimeService effectiveTimes;
    SessionUser admin;Long apartmentId;
    @BeforeEach void setup() {
        admin=SessionUser.from(users.findByUsername("test_admin").orElseThrow());
        var a=new Apartment();a.update("RESP-"+IDS.incrementAndGet(),1,new BigDecimal("80.00"));
        apartmentId=apartments.saveAndFlush(a).getId();
    }
    Instant at(int day){return LocalDate.of(2026,1,day).atTime(12,0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();}
    CreateHouseholdRequest.AccountInput account(){return new CreateHouseholdRequest.AccountInput("resp_"+IDS.incrementAndGet(),"Test-Only-2026",null);}
    HouseholdDetailResponse intake(int day) {
        return households.create(admin,new CreateHouseholdRequest(apartmentId,LocalDate.of(2026,1,day),null,
                new CreateHouseholdRequest.RepresentativeInput("Original head",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),account(),
                List.of(new CreateHouseholdRequest.MemberInput("Next head",LocalDate.of(1985,1,1),Gender.FEMALE,"Member",Long.toString(IDS.incrementAndGet()),null),
                        new CreateHouseholdRequest.MemberInput("Third head",LocalDate.of(1987,1,1),Gender.MALE,"Member",Long.toString(IDS.incrementAndGet()),null))));
    }
    HouseholdDetailResponse change(HouseholdDetailResponse h,int member,int day) {
        return households.changeRepresentative(admin,Long.valueOf(h.id()),new ChangeRepresentativeRequest(
                Long.valueOf(h.members().get(member).id()),account(),false,"Member",LocalDate.of(2026,1,day),"Test change"));
    }
    void moveOut(HouseholdDetailResponse h,int day){households.moveOut(admin,Long.valueOf(h.id()),new MoveOutHouseholdRequest(LocalDate.of(2026,1,day),"Test departure"));}
    void code(String expected,Runnable action){assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.code()).isEqualTo(expected));}
    void mutate(String sql,Object...args){jdbc.update(sql,args);em.clear();}
    long eventId(HouseholdDetailResponse h,String type) {
        return jdbc.queryForObject("SELECT id FROM residence_events WHERE household_id=? AND event_type=? AND (event_type<>'MOVE_IN' OR JSON_EXTRACT(after_snapshot,'$.representative.relationship')='HEAD') ORDER BY id LIMIT 1",Long.class,Long.valueOf(h.id()),type);
    }
    void confirm(long event,Instant at) {
        effectiveTimes.confirm(admin,event,new ConfirmResidenceTimeRequest(at,"Verified against handover record"));
        em.clear();
    }

    @Test void confirmsLegacyIntakeWithAuditAndUsesInclusiveStartBoundary() {
        var h=intake(1);long event=eventId(h,"MOVE_IN");
        confirm(event,at(1));
        assertThat(resolver.resolve(admin,apartmentId,at(1).minusNanos(1000))).isEmpty();
        assertThat(resolver.resolve(admin,apartmentId,at(1)).orElseThrow().householdId()).isEqualTo(Long.valueOf(h.id()));
        assertThat(jdbc.queryForObject("SELECT confirmed_by FROM residence_effective_time_confirmations WHERE residence_event_id=?",Long.class,event)).isEqualTo(admin.id());
        assertThat(jdbc.queryForObject("SELECT reason FROM residence_effective_time_confirmations WHERE residence_event_id=?",String.class,event)).contains("handover");
    }
    @Test void confirmsTouchingHouseholdIntervalsWithoutDoubleBillingAtHandover() {
        var old=intake(1);moveOut(old,10);var next=intake(10);
        confirm(eventId(old,"MOVE_OUT"),at(10));
        confirm(eventId(next,"MOVE_IN"),at(10));
        assertThat(resolver.resolve(admin,apartmentId,at(10).minusSeconds(1)).orElseThrow().householdId()).isEqualTo(Long.valueOf(old.id()));
        assertThat(resolver.resolve(admin,apartmentId,at(10)).orElseThrow().householdId()).isEqualTo(Long.valueOf(next.id()));
    }
    @Test void confirmsRepresentativeChangeAndPreservesPayerBeforeItsExactEffectiveTime() {
        var old=intake(1);var next=change(old,1,10);
        confirm(eventId(old,"CHANGE_REPRESENTATIVE"),at(10));
        assertThat(resolver.resolve(admin,apartmentId,at(10).minusSeconds(1)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(old.account().id()));
        assertThat(resolver.resolve(admin,apartmentId,at(10)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(next.account().id()));
    }
    @Test void confirmedTimesOrderTwoRepresentativeChangesOnTheSameDay() {
        var initial=intake(1);var second=change(initial,1,10);
        var third=households.changeRepresentative(admin,Long.valueOf(initial.id()),new ChangeRepresentativeRequest(
                Long.valueOf(initial.members().get(2).id()),account(),false,"Member",LocalDate.of(2026,1,10),"Second change today"));
        var ids=jdbc.queryForList("SELECT id FROM residence_events WHERE household_id=? AND event_type='CHANGE_REPRESENTATIVE' ORDER BY id",Long.class,Long.valueOf(initial.id()));
        // Confirm in reverse input order; snapshot links, rather than input order, establish chronology.
        confirm(ids.get(1),at(10).plusSeconds(3600));
        confirm(ids.get(0),at(10));
        assertThat(resolver.resolve(admin,apartmentId,at(10)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(second.account().id()));
        assertThat(resolver.resolve(admin,apartmentId,at(10).plusSeconds(3600)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(third.account().id()));
    }
    @Test void confirmationRejectsOverlapEvenWhenEarlierHouseholdIntakeHasNoExactTime() {
        var old=intake(1);moveOut(old,10);var next=intake(10);
        confirm(eventId(old,"MOVE_OUT"),at(10));
        assertThatThrownBy(()->confirm(eventId(next,"MOVE_IN"),at(10).minusSeconds(3600)))
                .isInstanceOfSatisfying(BusinessException.class,e->assertThat(e.fields()).containsKey("effectiveAt"));
    }
    @Test void confirmationCannotOverwriteAnAlreadyConfirmedTime() {
        var h=intake(1);long event=eventId(h,"MOVE_IN");confirm(event,at(1));
        code("RESIDENCE_TIME_ALREADY_CONFIRMED",()->confirm(event,at(1).plusSeconds(3600)));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM residence_effective_time_confirmations WHERE residence_event_id=?",Long.class,event)).isEqualTo(1);
    }
    @Test void rejectsWrongDateAndResidentConfirmationWithoutWritingAnAudit() {
        var h=intake(1);long event=eventId(h,"MOVE_IN");
        assertThatThrownBy(()->confirm(event,at(2))).isInstanceOf(BusinessException.class);
        var resident=SessionUser.from(users.findById(Long.valueOf(h.account().id())).orElseThrow());
        code("FORBIDDEN",()->effectiveTimes.confirm(resident,event,new ConfirmResidenceTimeRequest(at(1),"No access")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM residence_effective_time_confirmations WHERE residence_event_id=?",Long.class,event)).isZero();
    }
    @Test void newIntakeTodayHasPreciseTimeAndCanBeBilledImmediately() {
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var h=households.create(admin,new CreateHouseholdRequest(apartmentId,today,null,
                new CreateHouseholdRequest.RepresentativeInput("Today's head",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),account(),List.of()));
        LocalDateTime recordedAt=jdbc.queryForObject("SELECT effective_at FROM residence_events WHERE household_id=? AND event_type='MOVE_IN' ORDER BY id LIMIT 1",LocalDateTime.class,Long.valueOf(h.id()));
        assertThat(recordedAt).isNotNull();
        Instant justAfterRecordedMoveIn=recordedAt.toInstant(ZoneOffset.UTC).plusMillis(1);
        assertThat(resolver.resolve(admin,apartmentId,justAfterRecordedMoveIn).orElseThrow().householdId()).isEqualTo(Long.valueOf(h.id()));
        assertThat(resolver.check(admin).issues()).noneMatch(i->i.apartmentId().equals(apartmentId.toString()));
    }
    @Test void previewIdentifiesApartmentAndPendingEventsForLegacyIntakeToday() {
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var h=households.create(admin,new CreateHouseholdRequest(apartmentId,today,null,
                new CreateHouseholdRequest.RepresentativeInput("Legacy head",LocalDate.of(1980,1,1),Gender.MALE,null,Long.toString(IDS.incrementAndGet()),null),account(),List.of()));
        mutate("UPDATE residence_events SET effective_at=NULL WHERE household_id=?",Long.valueOf(h.id()));
        var issue=resolver.check(admin).issues().stream().filter(i->i.apartmentId().equals(apartmentId.toString())).findFirst().orElseThrow();
        assertThat(issue.apartmentCode()).startsWith("RESP-");
        assertThat(issue.events()).hasSize(1);
        assertThat(issue.events().get(0).householdId()).isEqualTo(h.id());
        assertThat(issue.events().get(0).eventType()).isEqualTo("MOVE_IN");
    }

    @Test void vacantAndLaterArrivalDoNotBecomeLiableOrGenerateAnInvoice() {
        long before=jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Long.class);
        assertThat(resolver.resolve(admin,apartmentId,at(5))).isEmpty();
        intake(20);
        assertThat(resolver.resolve(admin,apartmentId,at(5))).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Long.class)).isEqualTo(before);
    }
    @Test void choosesHistoricalHouseholdInSameMonthWithoutProrationOrFallbackToCurrentHousehold() {
        var old=intake(1);moveOut(old,15);var next=intake(20);
        var result=resolver.resolve(admin,apartmentId,at(10)).orElseThrow();
        assertThat(result.householdId()).isEqualTo(Long.valueOf(old.id()));
        assertThat(result.responsibleUserId()).isEqualTo(Long.valueOf(old.account().id()));
        assertThat(users.findById(result.responsibleUserId()).orElseThrow().isActive()).isFalse();
        assertThat(resolver.resolve(admin,apartmentId,at(17))).isEmpty();
        assertThat(resolver.resolve(admin,apartmentId,at(25)).orElseThrow().householdId()).isEqualTo(Long.valueOf(next.id()));
        assertThat(result.cutoff()).isEqualTo(at(10));
    }
    @Test void reconstructsOldHeadAcrossMultipleRealRepresentativeChanges() {
        var initial=intake(1);
        var fixed=resolver.resolve(admin,apartmentId,at(5)).orElseThrow();
        var second=change(initial,1,10);
        Long thirdId=Long.valueOf(initial.members().get(2).id());
        households.changeRepresentative(admin,Long.valueOf(initial.id()),new ChangeRepresentativeRequest(thirdId,account(),false,"Member",LocalDate.of(2026,1,20),"Third owner"));
        assertThat(resolver.resolve(admin,apartmentId,at(5))).contains(fixed);
        assertThat(resolver.resolve(admin,apartmentId,at(15)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(second.account().id()));
        assertThat(resolver.resolve(admin,apartmentId,at(25)).orElseThrow().representativeResidentId()).isEqualTo(thirdId);
    }
    @Test void lockedResponsibleAccountIsKeptAndExistingInvoiceIsNeverTransferred() {
        var h=intake(1);Long owner=Long.valueOf(h.account().id());
        jdbc.update("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(880001,2026,1,'Fixture only',?,'2026-01-20','2026-01-31')",admin.id());
        jdbc.update("INSERT INTO invoices(invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES('RESP-EXISTING',?,?,880001,?,'Snapshot',80,'Old head',960000,?,'2026-01-05 05:00:00')",apartmentId,Long.valueOf(h.id()),owner,admin.id());
        var next=change(h,1,10);
        assertThat(resolver.resolve(admin,apartmentId,at(5)).orElseThrow().responsibleUserId()).isEqualTo(owner);
        assertThat(resolver.resolve(admin,apartmentId,at(15)).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(next.account().id()));
        assertThat(jdbc.queryForObject("SELECT responsible_user_id FROM invoices WHERE invoice_no='RESP-EXISTING'",Long.class)).isEqualTo(owner);
        assertThat(jdbc.queryForObject("SELECT total_amount FROM invoices WHERE invoice_no='RESP-EXISTING'",BigDecimal.class)).isEqualByComparingTo("960000");
    }
    @Test void sameDayTransitionsAreAmbiguousAndTimezoneUsesVietnamNotUtc() {
        var h=intake(1);change(h,1,10);
        assertThat(resolver.resolve(admin,apartmentId,Instant.parse("2026-01-09T16:59:59Z")).orElseThrow().responsibleUserId()).isEqualTo(Long.valueOf(h.account().id()));
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->resolver.resolve(admin,apartmentId,Instant.parse("2026-01-09T17:00:00Z")));
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->resolver.resolve(admin,apartmentId,at(1)));
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->resolver.resolve(admin,apartmentId,at(10)));
    }
    @Test void touchingMoveOutAndMoveInOnCutoffDayDoesNotArbitrarilyChooseEitherHousehold() {
        var h=intake(1);moveOut(h,10);intake(10);
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->resolver.resolve(admin,apartmentId,at(10)));
    }
    @Test void overlappingHistoricalIntervalsAreRejected() {
        var h=intake(1);moveOut(h,15);intake(20);
        mutate("UPDATE households SET move_out_date='2026-01-30' WHERE id=?",Long.valueOf(h.id()));
        code("INVOICE_RESIDENCE_OVERLAP",()->resolver.resolve(admin,apartmentId,at(25)));
    }
    @Test void missingIntakeHistoryIsNotReplacedByCurrentHouseholdUser() {
        var h=intake(1);mutate("DELETE FROM residence_events WHERE household_id=? AND event_type='MOVE_IN'",Long.valueOf(h.id()));
        code("INVOICE_RESPONSIBILITY_HISTORY_MISSING",()->resolver.resolve(admin,apartmentId,at(5)));
    }
    @Test void missingAccountInHistoricalSnapshotFailsClearly() {
        var h=intake(1);
        mutate("UPDATE residence_events SET after_snapshot=JSON_SET(after_snapshot,'$.userId',999999999) WHERE household_id=? AND JSON_CONTAINS_PATH(after_snapshot,'one','$.userId')",Long.valueOf(h.id()));
        code("INVOICE_RESPONSIBILITY_HISTORY_MISSING",()->resolver.resolve(admin,apartmentId,at(5)));
    }
    @Test void brokenRepresentativeChainIsNotRepairedUsingCurrentOwner() {
        var h=intake(1);change(h,1,10);
        mutate("UPDATE residence_events SET before_snapshot=JSON_SET(before_snapshot,'$.accountId',1) WHERE household_id=? AND event_type='CHANGE_REPRESENTATIVE'",Long.valueOf(h.id()));
        code("INVOICE_RESPONSIBILITY_HISTORY_INVALID",()->resolver.resolve(admin,apartmentId,at(5)));
    }
    @Test void twoRepresentativeChangesOnSameEffectiveDayAreRejectedRatherThanSortedByRecordedTime() {
        var h=intake(1);change(h,1,10);
        households.changeRepresentative(admin,Long.valueOf(h.id()),new ChangeRepresentativeRequest(Long.valueOf(h.members().get(2).id()),account(),false,"Member",LocalDate.of(2026,1,10),"Same day"));
        code("INVOICE_CUTOFF_TIME_AMBIGUOUS",()->resolver.resolve(admin,apartmentId,at(15)));
    }
    @Test void inconsistentCurrentAccountAndMalformedSnapshotAreRejected() {
        var h=intake(1);
        mutate("UPDATE households SET user_id=? WHERE id=?",admin.id(),Long.valueOf(h.id()));
        code("INVOICE_RESPONSIBILITY_HISTORY_INVALID",()->resolver.resolve(admin,apartmentId,at(5)));
        mutate("UPDATE residence_events SET after_snapshot=NULL WHERE household_id=? AND JSON_CONTAINS_PATH(after_snapshot,'one','$.userId')",Long.valueOf(h.id()));
        code("INVOICE_RESPONSIBILITY_HISTORY_MISSING",()->resolver.resolve(admin,apartmentId,at(5)));
    }
    @Test void validatesInputsAndManagementAccessWithoutOpeningAnApi() {
        var h=intake(1);
        var staff=SessionUser.from(users.findByUsername("test_staff").orElseThrow());
        assertThat(resolver.resolve(staff,apartmentId,at(5))).isPresent();
        code("FORBIDDEN",()->resolver.resolve(SessionUser.from(users.findById(Long.valueOf(h.account().id())).orElseThrow()),apartmentId,at(5)));
        code("UNAUTHENTICATED",()->resolver.resolve(null,apartmentId,at(5)));
        code("APARTMENT_NOT_FOUND",()->resolver.resolve(admin,999999999L,at(5)));
        assertThatThrownBy(()->resolver.resolve(admin,apartmentId,null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(()->resolver.resolve(admin,null,at(5))).isInstanceOf(BusinessException.class);
    }
}
