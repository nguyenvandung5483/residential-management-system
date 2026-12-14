package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "PERIOD_MIGRATION_TEST_DB_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "PERIOD_BASELINE_TEST_DB_URL", matches = ".+")
class FeePeriodMigrationTest {
    @TempDir Path migrations;

    @Test void upgradesV17WithoutChangingExistingRowsAndMatchesFreshB18WithFinancialConstraints() throws Exception {
        String upgrade = System.getenv("PERIOD_MIGRATION_TEST_DB_URL"), baseline = System.getenv("PERIOD_BASELINE_TEST_DB_URL");
        for (String url : List.of(upgrade, baseline)) {
            TestDatabaseGuard.validateTestUrl(url, System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url, System.getenv("TEST_DB_URL"));
            try (var connection = connect(url)) {
                assertThat(rows(connection, "select table_name from information_schema.tables where table_schema=database()"))
                        .as("Migration requires a fresh isolated empty test schema").isEmpty();
            }
        }
        TestDatabaseGuard.validateTestUrl(upgrade, baseline);
        for (String file : List.of("B17__database.sql", "V18__fee_periods_and_prices.sql")) {
            try (var source = getClass().getResourceAsStream("/db/migration/" + file)) { assertThat(source).isNotNull(); Files.copy(source, migrations.resolve(file)); }
        }
        configure(upgrade).locations("filesystem:" + migrations.toAbsolutePath()).target("17").load().migrate();
        try (var c = connect(upgrade); var sql = c.createStatement()) {
            seedReferences(sql);
            sql.executeUpdate("insert into apartments(id,code,floor,area,created_at,updated_at) values(100001,'PERIOD-SENTINEL',30,100.25,now(6),now(6))");
            var users = rows(c, "select * from users order by id");
            var fees = rows(c, "select * from fee_types order by id");
            var apartments = rows(c, "select * from apartments order by id");
            String oldColumns = "select table_name,column_name,column_type,is_nullable,extra from information_schema.columns where table_schema=database() and table_name not in ('flyway_schema_history','fee_periods','period_fee_items') order by table_name,ordinal_position";
            var before = rows(c, oldColumns);
            var migrated = configure(upgrade).locations("filesystem:" + migrations.toAbsolutePath()).load();
            assertThat(migrated.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(migrated.validateWithResult().validationSuccessful).isTrue();
            assertThat(migrated.migrate().migrationsExecuted).isZero();
            assertThat(rows(c, oldColumns)).isEqualTo(before);
            assertThat(rows(c, "select * from users order by id")).isEqualTo(users);
            assertThat(rows(c, "select * from fee_types order by id")).isEqualTo(fees);
            assertThat(rows(c, "select * from apartments order by id")).isEqualTo(apartments);
            assertThat(rows(c, "select * from fee_periods")).isEmpty();
            assertThat(rows(c, "select * from period_fee_items")).isEmpty();
        }
        Path freshFiles = Files.createDirectory(migrations.resolve("phase10-baseline"));
        try (var snapshot = getClass().getResourceAsStream("/db/migration/B18__database.sql")) {
            assertThat(snapshot).isNotNull(); Files.copy(snapshot, freshFiles.resolve("B18__database.sql"));
        }
        var fresh = configure(baseline).locations("filesystem:" + freshFiles.toAbsolutePath()).load(); fresh.migrate(); fresh.validate();
        assertThat(fresh.info().current().getVersion().getVersion()).isEqualTo("18");
        try (var a = connect(upgrade); var b = connect(baseline); var sql = b.createStatement()) {
            for (String query : List.of(
                    "select table_name,column_name,column_type,is_nullable,coalesce(column_default,'<NULL>'),extra from information_schema.columns where table_schema=database() and table_name in ('fee_periods','period_fee_items') order by table_name,ordinal_position",
                    "select table_name,index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name in ('fee_periods','period_fee_items') order by table_name,index_name,seq_in_index",
                    "select table_name,constraint_name,referenced_table_name,delete_rule,update_rule from information_schema.referential_constraints where constraint_schema=database() and table_name in ('fee_periods','period_fee_items') order by table_name,constraint_name",
                    "select c.constraint_name,c.check_clause from information_schema.check_constraints c join information_schema.table_constraints t on t.constraint_schema=c.constraint_schema and t.constraint_name=c.constraint_name where c.constraint_schema=database() and t.table_name in ('fee_periods','period_fee_items') order by c.constraint_name")) {
                assertThat(rows(a, query)).isEqualTo(rows(b, query));
            }
            assertThat(rows(b, "select column_name from information_schema.columns where table_schema=database() and table_name='period_fee_items' order by ordinal_position"))
                    .containsExactly("id", "fee_period_id", "fee_type_id", "unit", "unit_price", "created_at");
            assertThat(rows(b, "select column_type from information_schema.columns where table_schema=database() and table_name='period_fee_items' and column_name='unit_price'"))
                    .containsExactly("decimal(15,2)");
            seedReferences(sql); verifyConstraints(a); verifyConstraints(b);
        }
    }
    void seedReferences(Statement sql) throws SQLException {
        sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100001,'period_sentinel','test-only','Keep User','STAFF',true,0,now(6),now(6))");
        sql.executeUpdate("insert into fee_types(id,code,name,description) values(100001,'SERVICE','Service sentinel','Preserved')");
    }
    void verifyConstraints(Connection c) throws Exception {
        try (var sql = c.createStatement()) {
            sql.executeUpdate("insert into fee_periods(id,year,month,created_by) values(100001,2026,1,100001)");
            for (String invalid : List.of(
                    "insert into fee_periods(year,month,created_by) values(2026,1,100001)",
                    "insert into fee_periods(year,month,created_by) values(2026,0,100001)",
                    "insert into fee_periods(year,month,created_by) values(2026,13,100001)",
                    "insert into fee_periods(year,month,created_by) values(0,1,100001)",
                    "insert into fee_periods(year,month,created_by) values(10000,1,100001)",
                    "insert into fee_periods(year,month,created_by) values(2026,2,999999)",
                    "insert into fee_periods(year,month,created_by,status) values(2026,2,100001,'CLOSED')",
                    "insert into fee_periods(year,month,created_by,closed_at) values(2026,2,100001,now(6))",
                    "insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100001,0)",
                    "insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100001,-1)",
                    "insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(999999,100001,1)",
                    "insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,999999,1)",
                    "insert into period_fee_items(fee_period_id,fee_type_id,unit_price,unit) values(100001,100001,1,'FIXED')")) {
                assertThatThrownBy(() -> sql.executeUpdate(invalid)).isInstanceOf(SQLException.class);
            }
            sql.executeUpdate("insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100001,9999999999999.99)");
            assertThat(rows(c, "select unit,unit_price from period_fee_items")).containsExactly("VND/M2/MONTH|9999999999999.99");
            assertThat(rows(c, "select status,pricing_locked_at,closed_at from fee_periods")).containsExactly("OPEN|<NULL>|<NULL>");
            for (String invalid : List.of("insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100001,1)",
                    "delete from fee_periods where id=100001", "delete from fee_types where id=100001", "delete from users where id=100001"))
                assertThatThrownBy(() -> sql.executeUpdate(invalid)).isInstanceOf(SQLException.class);
            sql.executeUpdate("update fee_periods set status='CLOSED',closed_at=now(6) where id=100001");
            assertThat(rows(c, "select unit_price from period_fee_items")).containsExactly("9999999999999.99");
        }
    }
    org.flywaydb.core.api.configuration.FluentConfiguration configure(String url) {
        return Flyway.configure().dataSource(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD"));
    }
    Connection connect(String url) throws SQLException { return DriverManager.getConnection(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD")); }
    List<String> rows(Connection c, String query) throws SQLException {
        var result = new ArrayList<String>();
        try (var sql = c.createStatement(); var rows = sql.executeQuery(query)) {
            while (rows.next()) {
                var parts = new ArrayList<String>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) parts.add(Objects.toString(rows.getString(i), "<NULL>"));
                result.add(String.join("|", parts));
            }
        }
        return result;
    }
}
