package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

/** Both URLs must point to fresh isolated test schemas; never cleans/resets a database. */
@EnabledIfEnvironmentVariable(named = "FEE_MIGRATION_TEST_DB_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "FEE_BASELINE_TEST_DB_URL", matches = ".+")
class FeeTypeMigrationTest {
    @TempDir Path migrations;

    @Test void upgradePreservesExistingDataAndMatchesNewDatabaseBaseline() throws Exception {
        String upgrade = System.getenv("FEE_MIGRATION_TEST_DB_URL"), baseline = System.getenv("FEE_BASELINE_TEST_DB_URL");
        for (String url : List.of(upgrade, baseline)) {
            TestDatabaseGuard.validateTestUrl(url, System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url, System.getenv("TEST_DB_URL"));
            try (var c = connect(url)) {
                assertThat(rows(c, "select table_name from information_schema.tables where table_schema=database()"))
                        .as("Migration test requires an empty isolated schema").isEmpty();
            }
        }
        TestDatabaseGuard.validateTestUrl(upgrade, baseline);
        for (String file : List.of("B16__database.sql", "V17__fee_types.sql")) {
            try (var source = getClass().getResourceAsStream("/db/migration/" + file)) {
                assertThat(source).isNotNull(); Files.copy(source, migrations.resolve(file));
            }
        }
        var old = configure(upgrade).locations("filesystem:" + migrations.toAbsolutePath()).target("16").load();
        old.migrate();
        try (var c = connect(upgrade); var sql = c.createStatement()) {
            sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100001,'fee_migration_sentinel','test-only','Keep User','STAFF',true,0,now(6),now(6))");
            sql.executeUpdate("insert into apartments(id,code,floor,area,created_at,updated_at) values(100001,'FEE-SENTINEL',30,100.25,now(6),now(6))");
            var userBefore = rows(c, "select * from users order by id");
            var apartmentBefore = rows(c, "select * from apartments order by id");
            var columnsBefore = rows(c, "select table_name,column_name,column_type,is_nullable,extra from information_schema.columns where table_schema=database() and table_name<>'flyway_schema_history' order by table_name,ordinal_position");
            var upgraded = configure(upgrade).locations("filesystem:" + migrations.toAbsolutePath()).load();
            assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(upgraded.validateWithResult().validationSuccessful).isTrue();
            assertThat(upgraded.migrate().migrationsExecuted).isZero();
            assertThat(rows(c, "select * from users order by id")).isEqualTo(userBefore);
            assertThat(rows(c, "select * from apartments order by id")).isEqualTo(apartmentBefore);
            assertThat(rows(c, "select table_name,column_name,column_type,is_nullable,extra from information_schema.columns where table_schema=database() and table_name not in ('fee_types','flyway_schema_history') order by table_name,ordinal_position"))
                    .isEqualTo(columnsBefore);
            assertThat(rows(c, "select * from fee_types")).isEmpty();
        }
        // Pin the historical Phase 9 baseline independently of later baseline versions.
        Path freshFiles = Files.createDirectory(migrations.resolve("phase9-baseline"));
        try (var snapshot = getClass().getResourceAsStream("/db/migration/B17__database.sql")) {
            assertThat(snapshot).isNotNull(); Files.copy(snapshot, freshFiles.resolve("B17__database.sql"));
        }
        var fresh = configure(baseline).locations("filesystem:" + freshFiles.toAbsolutePath()).load();
        fresh.migrate(); fresh.validate();
        assertThat(fresh.info().current().getVersion().getVersion()).isEqualTo("17");
        try (var a = connect(upgrade); var b = connect(baseline)) {
            String columns = "select column_name,column_type,is_nullable,coalesce(column_default,'<NULL>'),extra,collation_name from information_schema.columns where table_schema=database() and table_name='fee_types' order by ordinal_position";
            String indexes = "select index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name='fee_types' order by index_name,seq_in_index";
            assertThat(rows(a, columns)).isEqualTo(rows(b, columns));
            assertThat(rows(a, indexes)).isEqualTo(rows(b, indexes));
            assertThat(rows(b, "select column_name from information_schema.columns where table_schema=database() and table_name='fee_types' order by ordinal_position"))
                    .containsExactly("id", "code", "name", "description", "calculation_method", "active", "created_at", "updated_at");
            verifyConstraints(a); verifyConstraints(b);
        }
    }

    void verifyConstraints(Connection c) throws Exception {
        try (var sql = c.createStatement()) {
            sql.executeUpdate("insert into fee_types(code,name) values('SERVICE','Service test')");
            for (String invalid : List.of(
                    "insert into fee_types(code,name) values('PARKING','Parking')",
                    "insert into fee_types(code,name) values('service','Lower case')",
                    "insert into fee_types(code,name) values('SERVICE','Duplicate code')",
                    "insert into fee_types(code,name) values('MANAGEMENT','SERVICE TEST')",
                    "insert into fee_types(code,name) values('MANAGEMENT','   ')",
                    "insert into fee_types(code,name,calculation_method) values('MANAGEMENT','Wrong method','FIXED')",
                    "insert into fee_types(code,name,active) values('MANAGEMENT','Wrong status',2)")) {
                assertThatThrownBy(() -> sql.executeUpdate(invalid)).isInstanceOf(SQLException.class);
            }
            sql.executeUpdate("insert into fee_types(code,name) values('MANAGEMENT','Management test')");
            assertThat(rows(c, "select calculation_method,active from fee_types order by code")).containsExactly("BY_AREA|1", "BY_AREA|1");
        }
    }
    org.flywaydb.core.api.configuration.FluentConfiguration configure(String url) {
        return Flyway.configure().dataSource(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD"));
    }
    Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, System.getenv("TEST_DB_USERNAME"), System.getenv("TEST_DB_PASSWORD"));
    }
    List<String> rows(Connection connection, String query) throws SQLException {
        var values = new ArrayList<String>();
        try (var sql = connection.createStatement(); var rows = sql.executeQuery(query)) {
            while (rows.next()) {
                var parts = new ArrayList<String>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) parts.add(Objects.toString(rows.getString(i), "<NULL>"));
                values.add(String.join("|", parts));
            }
        }
        return values;
    }
}
