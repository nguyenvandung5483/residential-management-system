package com.bluemoon;

import com.bluemoon.modules.apartment.entity.Apartment;
import com.bluemoon.modules.household.entity.Household;
import com.bluemoon.modules.fee.entity.*;
import com.bluemoon.modules.user.entity.UserAccount;
import com.bluemoon.modules.invoice.entity.*;
import com.bluemoon.modules.invoice.repository.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.*;
import org.springframework.test.context.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"dev","test"})
@ContextConfiguration(initializers=TestDatabaseGuard.class)
@Transactional
class InvoiceRepositoryIntegrationTest {
    @Autowired InvoiceRepository invoices;
    @Autowired InvoiceItemRepository items;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @BeforeEach void seed() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoices",Integer.class)).isZero();
        jdbc.execute((ConnectionCallback<Void>) c->{InvoiceTestFixtures.seed(c);return null;});
    }
    Invoice invoice(String no,BigDecimal total) {
        return new Invoice(no,em.getReference(Apartment.class,100001L),em.getReference(Household.class,100001L),
                em.getReference(FeePeriod.class,100001L),em.getReference(UserAccount.class,100002L),"INV-01",
                new BigDecimal("80.00"),"Original payer",total,em.getReference(UserAccount.class,100001L),
                Instant.parse("2027-01-01T02:00:00.123456Z"));
    }
    @Test void persistsAndReadsSnapshotsWithHistoricalHouseholdAndFixedResponsibleAccount() {
        var invoice=invoices.saveAndFlush(invoice("INV-REPO-1",new BigDecimal("960000")));
        var service=items.saveAndFlush(new InvoiceItem(invoice,em.getReference(FeeType.class,100001L),"Old service",
                "VND/M2/MONTH",new BigDecimal("80"),new BigDecimal("5000"),new BigDecimal("400000")));
        items.saveAndFlush(new InvoiceItem(invoice,em.getReference(FeeType.class,100002L),"Old management",
                "VND/M2/MONTH",new BigDecimal("80"),new BigDecimal("7000"),new BigDecimal("560000")));
        var id=invoice.getId();em.clear();
        var loaded=invoices.findByInvoiceNo("INV-REPO-1").orElseThrow();
        assertThat(loaded.getStatus()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(loaded.getApartment().getId()).isEqualTo(100001L);
        assertThat(loaded.getHousehold().getMoveOutDate()).isNotNull();
        assertThat(loaded.getResponsibleUser().getId()).isEqualTo(100002L);
        assertThat(loaded.getIssuedBy().getId()).isEqualTo(100001L);
        assertThat(loaded.getIssuedAt()).isEqualTo(Instant.parse("2027-01-01T02:00:00.123456Z"));
        assertThat(invoices.findByApartmentIdAndFeePeriodId(100001L,100001L)).get().extracting(Invoice::getId).isEqualTo(id);
        assertThat(items.findByInvoiceIdOrderByIdAsc(id)).hasSize(2).first().extracting(InvoiceItem::getId).isEqualTo(service.getId());
        assertThat(items.findByInvoiceIdOrderByIdAsc(id)).extracting(InvoiceItem::getAmount).containsExactly(new BigDecimal("400000"),new BigDecimal("560000"));
        jdbc.update("INSERT INTO users(id,username,password_hash,full_name,role,created_at,updated_at) VALUES(100005,'invoice_replacement','test-only','Replacement','RESIDENT',NOW(6),NOW(6))");
        jdbc.update("UPDATE households SET user_id=100005 WHERE id=100001");
        jdbc.update("UPDATE apartments SET code='RENAMED',area=90 WHERE id=100001");
        jdbc.update("UPDATE users SET full_name='Renamed payer' WHERE id=100002");
        jdbc.update("UPDATE fee_types SET name='Renamed service',active=FALSE WHERE id=100001");
        em.clear();loaded=invoices.findById(id).orElseThrow();
        assertThat(loaded.getHousehold().getUser().getId()).isEqualTo(100005L);
        assertThat(loaded.getResponsibleUser().getId()).isEqualTo(100002L);
        assertThat(loaded.getPayerNameSnapshot()).isEqualTo("Original payer");
        assertThat(loaded.getApartmentCodeSnapshot()).isEqualTo("INV-01");
        assertThat(loaded.getApartmentAreaSnapshot()).isEqualByComparingTo("80.00");
        assertThat(loaded.getTotalAmount()).isEqualByComparingTo("960000");
        var row=items.findById(service.getId()).orElseThrow();
        assertThat(row.getFeeNameSnapshot()).isEqualTo("Old service");
        assertThat(row.getUnitSnapshot()).isEqualTo("VND/M2/MONTH");
        assertThat(row.getAreaSnapshot()).isEqualByComparingTo("80");
        assertThat(row.getUnitPriceSnapshot()).isEqualByComparingTo("5000");
        assertThat(row.getInvoice().getId()).isEqualTo(id);
        assertThat(row.getFeeType().getId()).isEqualTo(100001L);
    }
    @Test void preservesEighteenDigitMoneyAndRejectsImplicitRoundingInEntityConstructors() {
        var stored=invoices.saveAndFlush(invoice("INV-EXACT",new BigDecimal("999999999999999999")));
        var id=stored.getId();em.clear();
        assertThat(invoices.findById(id).orElseThrow().getTotalAmount()).isEqualTo(new BigDecimal("999999999999999999"));
        assertThatThrownBy(()->invoice("INV-FRACTION",new BigDecimal("1.01"))).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(()->new InvoiceItem(stored,em.getReference(FeeType.class,100001L),"Service","VND/M2/MONTH",
                new BigDecimal("1"),new BigDecimal("1.001"),new BigDecimal("1"))).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(()->new InvoiceItem(stored,em.getReference(FeeType.class,100001L),"Service","VND/M2/MONTH",
                new BigDecimal("1.001"),new BigDecimal("1"),new BigDecimal("1"))).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(()->new InvoiceItem(stored,em.getReference(FeeType.class,100001L),"Service","VND/M2/MONTH",
                new BigDecimal("1"),new BigDecimal("1"),new BigDecimal("1.5"))).isInstanceOf(ArithmeticException.class);
    }
}
