package com.bluemoon;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "RECEIPT_MIGRATION_TEST_DB_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "RECEIPT_BASELINE_TEST_DB_URL", matches = ".+")
class ReceiptMigrationTest {
    @TempDir Path files;

    @Test
    void upgradesB23ToV24PreservingExistingDataAndMatchesB24Baseline() throws Exception {
        String upgrade = System.getenv("RECEIPT_MIGRATION_TEST_DB_URL");
        String fresh = System.getenv("RECEIPT_BASELINE_TEST_DB_URL");
        for (String url : List.of(upgrade, fresh)) {
            TestDatabaseGuard.validateTestUrl(url, System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url, System.getenv("TEST_DB_URL"));
            try (var c = connect(url)) {
                assertThat(rows(c, "select table_name from information_schema.tables where table_schema=database()")).isEmpty();
            }
        }
        TestDatabaseGuard.validateTestUrl(upgrade, fresh);

        Path oldDir = Files.createDirectory(files.resolve("upgrade"));
        Path cleanDir = Files.createDirectory(files.resolve("fresh"));
        copy("B23__database.sql", oldDir);
        copy("V24__receipts.sql", oldDir);
        copy("B23__database.sql", cleanDir);
        copy("V24__receipts.sql", cleanDir);

        flyway(upgrade, oldDir).target("23").load().migrate();
        try (var c = connect(upgrade); var sql = c.createStatement()) {
            seedSentinelData(sql);
            var usersBefore = rows(c, "select id,username,role,active from users order by id");
            var householdsBefore = rows(c, "select id,apartment_id,user_id,move_in_date,move_out_date from households order by id");
            var residentsBefore = rows(c, "select id,household_id,full_name,identity_number,active from residents order by id");
            var periodsBefore = rows(c, "select id,year,month,name,status from fee_periods order by id");

            flyway(upgrade, oldDir).load().migrate();
            assertThat(flyway(upgrade, oldDir).load().migrate().migrationsExecuted).isZero();
            assertThat(rows(c, "select id,username,role,active from users order by id")).isEqualTo(usersBefore);
            assertThat(rows(c, "select id,apartment_id,user_id,move_in_date,move_out_date from households order by id")).isEqualTo(householdsBefore);
            assertThat(rows(c, "select id,household_id,full_name,identity_number,active from residents order by id")).isEqualTo(residentsBefore);
            assertThat(rows(c, "select id,year,month,name,status from fee_periods order by id")).isEqualTo(periodsBefore);
            assertThat(rows(c, "select count(*) from receipts")).containsExactly("0");
        }

        flyway(fresh, cleanDir).load().migrate();
        try (var a = connect(upgrade); var b = connect(fresh); var sql = b.createStatement()) {
            seedSentinelData(sql);
            for (String query : List.of(
                    "select table_name,column_name,column_type,is_nullable,coalesce(column_default,'<NULL>') from information_schema.columns where table_schema=database() and table_name='receipts' order by ordinal_position",
                    "select table_name,index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name='receipts' order by index_name,seq_in_index",
                    "select table_name,constraint_name,referenced_table_name,delete_rule,update_rule from information_schema.referential_constraints where constraint_schema=database() and table_name='receipts' order by constraint_name")) {
                assertThat(rows(a, query)).isEqualTo(rows(b, query));
            }
            verifyConstraints(a);
            verifyConstraints(b);
        }
    }

    private void seedSentinelData(Statement sql) throws SQLException {
        sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100001,'receipt_staff','test-only','Staff Sentinel','STAFF',true,0,now(6),now(6))");
        sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100002,'receipt_resident','test-only','Resident Sentinel','RESIDENT',true,0,now(6),now(6))");
        sql.executeUpdate("insert into apartments(id,code,floor,area,created_at,updated_at) values(100001,'P-1401',14,82,now(6),now(6))");
        sql.executeUpdate("insert into households(id,apartment_id,user_id,move_in_date,created_at,updated_at) values(100001,100001,100002,'2026-01-01',now(6),now(6))");
        sql.executeUpdate("insert into residents(id,household_id,full_name,birth_date,gender,relationship,identity_number,active,created_at,updated_at) values(100001,100001,'Resident Sentinel','1990-01-01','MALE','Chủ hộ','088800011122',true,now(6),now(6))");
        sql.executeUpdate("insert into fee_periods(id,year,month,created_by,name) values(100001,2026,12,100001,'Kỳ thu T12/2026')");
    }

    private void verifyConstraints(Connection c) throws SQLException {
        try (var sql = c.createStatement()) {
            // Invalid amounts, blank code, mismatched INVOICE/DONATION source, and CASH without confirmed_by
            for (String invalidSql : List.of(
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('PT-ERR-1','INVOICE','CASH',9001,100001,100001,100002,'Resident Sentinel','P-1401','Bad amount',0,100001,now(6))",
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('   ','INVOICE','CASH',9002,100001,100001,100002,'Resident Sentinel','P-1401','Blank code',1000,100001,now(6))",
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,donation_campaign_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('PT-ERR-3','INVOICE','QR',null,null,100001,100001,100002,'Resident Sentinel','P-1401','Missing invoice id',1000,null,now(6))",
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,donation_campaign_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('PT-ERR-4','DONATION','CASH',9003,8001,100001,100001,100002,'Resident Sentinel','P-1401','Donation with invoice id',1000,100001,now(6))",
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('PT-ERR-5','INVOICE','CASH',9004,100001,100001,100002,'Resident Sentinel','P-1401','Cash missing actor',1000,null,now(6))")) {
                assertThatThrownBy(() -> sql.executeUpdate(invalidSql)).isInstanceOf(SQLException.class);
            }

            // Valid QR invoice receipt & duplicate invoice_id unique block
            sql.executeUpdate("insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,items_snapshot,amount,confirmed_by,payment_channel,paid_at) values('PT-OK-INV1','INVOICE','QR',9100,100001,100001,100002,'Resident Sentinel','P-1401','Hóa đơn QR','[{\"name\":\"Phí QL\",\"amount\":500000}]',500000,null,'VIETQR',now(6))");
            assertThatThrownBy(() -> sql.executeUpdate(
                    "insert into receipts(receipt_code,receipt_type,payment_method,invoice_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,paid_at) values('PT-OK-INV2','INVOICE','CASH',9100,100001,100001,100002,'Resident Sentinel','P-1401','Dup invoice',500000,100001,now(6))"))
                    .isInstanceOf(SQLException.class);

            // Multiple CASH donations in same campaign allowed
            sql.executeUpdate("insert into receipts(receipt_code,receipt_type,payment_method,donation_campaign_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,payment_channel,paid_at) values('PT-OK-DON1','DONATION','CASH',8100,100001,100001,100002,'Resident Sentinel','P-1401','Ủng hộ lần 1',200000,100001,'CASH_COUNTER',now(6))");
            sql.executeUpdate("insert into receipts(receipt_code,receipt_type,payment_method,donation_campaign_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,amount,confirmed_by,payment_channel,paid_at) values('PT-OK-DON2','DONATION','CASH',8100,100001,100001,100002,'Resident Sentinel','P-1401','Ủng hộ lần 2',150000,100001,'CASH_COUNTER',now(6))");

            // RESTRICT FKs prevent deleting referenced household or user
            assertThatThrownBy(() -> sql.executeUpdate("delete from households where id=100001")).isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> sql.executeUpdate("delete from users where id=100001")).isInstanceOf(SQLException.class);
        }
    }

    private void copy(String name, Path dir) throws Exception {
        try (var in = getClass().getResourceAsStream("/db/migration/" + name)) {
            assertThat(in).isNotNull();
            Files.copy(in, dir.resolve(name));
        }
    }

    private org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url, Path dir) {
        return Flyway.configure()
                .dataSource(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD"))
                .locations("filesystem:" + dir.toAbsolutePath());
    }

    private Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD"));
    }

    private List<String> rows(Connection c, String query) throws SQLException {
        var out = new ArrayList<String>();
        try (var sql = c.createStatement(); var r = sql.executeQuery(query)) {
            while (r.next()) {
                var parts = new ArrayList<String>();
                for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) {
                    parts.add(Objects.toString(r.getString(i), "<NULL>"));
                }
                out.add(String.join("|", parts));
            }
        }
        return out;
    }
}
