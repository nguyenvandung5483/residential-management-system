package com.bluemoon;

import java.sql.DriverManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Run only against a newly provisioned, separate schema ending in _test. */
@EnabledIfEnvironmentVariable(named="CONTACT_MIGRATION_TEST_DB_URL", matches=".+")
class ContactMigrationTest {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path legacyMigrations;
    @Test void upgradesLegacyContactsWithoutLosingValuesOrOverwritingAccountEmail() throws Exception {
        String url = System.getenv("CONTACT_MIGRATION_TEST_DB_URL");
        TestDatabaseGuard.validateTestUrl(url, System.getenv("DB_URL"));
        TestDatabaseGuard.validateTestUrl(System.getenv("TEST_DB_URL"), System.getenv("DB_URL"));
        TestDatabaseGuard.validateTestUrl(url, System.getenv("TEST_DB_URL"));
        String user = System.getenv("TEST_DB_USERNAME");
        String password = System.getenv("TEST_DB_PASSWORD");
        try (var connection = DriverManager.getConnection(url, user, password); var sql = connection.createStatement()) {
            try (var tables = sql.executeQuery("select count(*) from information_schema.tables where table_schema=database()")) {
                tables.next(); assertThat(tables.getInt(1)).as("Migration fixture requires a fresh isolated schema").isZero();
            }
        }
        // Exclude baseline snapshots when reconstructing the pre-baseline V1-V8 fixture.
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/db/migration"))) {
            for (var file : files.filter(path -> path.getFileName().toString().startsWith("V")).toList()) {
                java.nio.file.Files.copy(file, legacyMigrations.resolve(file.getFileName()));
            }
        }
        Flyway.configure().dataSource(url,user,password)
                .locations("filesystem:" + legacyMigrations.toAbsolutePath()).target("8").load().migrate();
        try (var connection = DriverManager.getConnection(url,user,password); var sql=connection.createStatement()) {
            sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,email,phone,created_at,updated_at) values(100001,'migration_head','unused-test-hash','Head','RESIDENT',true,0,'account@example.test','0900000001',now(6),now(6))");
            sql.executeUpdate("insert into apartments(id,code,floor,area,status,owner_user_id,created_at,updated_at) values(100001,'MIG-1',1,80,'ACTIVE',100001,now(6),now(6))");
            sql.executeUpdate("insert into households(id,code,apartment_id,status,created_at,updated_at) values(100001,'MIG-H1',100001,'ACTIVE',now(6),now(6))");
            sql.executeUpdate("insert into residents(id,household_id,full_name,relationship,email,status,created_at,updated_at) values(100001,100001,'Head','Legacy head','resident@example.test','RESIDING',now(6),now(6))");
            sql.executeUpdate("update households set representative_resident_id=100001 where id=100001");
            sql.executeUpdate("insert into residents(id,household_id,full_name,relationship,email,status,created_at,updated_at) values(100002,100001,'Child','Child','child@example.test','RESIDING',now(6),now(6))");
        }
        Flyway.configure().dataSource(url,user,password).target("10").load().migrate();
        try (var connection = DriverManager.getConnection(url,user,password); var sql = connection.createStatement()) {
            sql.executeUpdate("insert into residence_requests(household_id,resident_id,request_data,before_snapshot,reason,requested_by) values(100001,100001,JSON_OBJECT('fullName','Head'),JSON_OBJECT('fullName','Head'),'Legacy pending update',100001)");
            sql.executeUpdate("insert into users(username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values('unresolved_owner','test-only','Unresolved legacy account','OWNER',true,0,now(6),now(6))");
        }
        assertThatThrownBy(() -> Flyway.configure().dataSource(url,user,password).target("11").load().migrate())
                .hasStackTraceContaining("Resolve legacy OWNER accounts");
        try (var connection = DriverManager.getConnection(url,user,password); var sql = connection.createStatement()) {
            try (var row = sql.executeQuery("select role from users where username='unresolved_owner'")) {
                assertThat(row.next()).isTrue(); assertThat(row.getString(1)).isEqualTo("OWNER");
            }
            // Explicit fixture-only decision, never performed by the migration itself.
            sql.executeUpdate("update users set role='RESIDENT',auth_version=auth_version+1 where username='unresolved_owner'");
        }
        Flyway.configure().dataSource(url,user,password).load().repair();
        Flyway.configure().dataSource(url,user,password).target("14").load().migrate();
        // V15 requires explicit move_in_date, date_of_birth, and gender instead of guessing defaults.
        assertThatThrownBy(() -> Flyway.configure().dataSource(url,user,password).load().migrate())
                .hasStackTraceContaining("Resolve households missing apartment_id, user_id, or move_in_date before applying V15");
        try (var connection = DriverManager.getConnection(url,user,password); var sql = connection.createStatement()) {
            sql.executeUpdate("update households set move_in_date='2026-01-01' where id=100001");
            sql.executeUpdate("update residents set date_of_birth='1990-01-01',gender='MALE',national_id='090000100001' where id=100001");
            sql.executeUpdate("update residents set date_of_birth='2015-05-05',gender='FEMALE',national_id='090000100002' where id=100002");
        }
        Flyway.configure().dataSource(url,user,password).load().repair();
        Flyway.configure().dataSource(url,user,password).load().migrate();
        try (var connection = DriverManager.getConnection(url,user,password); var sql=connection.createStatement()) {
            try (var rows=sql.executeQuery("select u.phone,u.email,h.user_id,h.move_in_date,h.move_out_date,r.phone,r.relationship,r.active from users u join households h on h.user_id=u.id join residents r on r.household_id=h.id and r.relationship='HEAD' and r.active=true where u.id=100001")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isNull();
                assertThat(rows.getString(2)).isEqualTo("account@example.test");
                assertThat(rows.getLong(3)).isEqualTo(100001L);
                assertThat(rows.getString(4)).isEqualTo("2026-01-01");
                assertThat(rows.getString(5)).isNull();
                assertThat(rows.getString(6)).isEqualTo("0900000001");
                assertThat(rows.getString(7)).isEqualTo("HEAD");
                assertThat(rows.getBoolean(8)).isTrue();
            }
            try (var rows=sql.executeQuery("select count(*) from legacy_contact_archive")) {
                rows.next(); assertThat(rows.getInt(1)).isEqualTo(3);
            }
            try (var rows=sql.executeQuery("select count(*) from residents where active=true")) {
                rows.next(); assertThat(rows.getInt(1)).isEqualTo(2);
            }
            assertThatThrownBy(() -> sql.executeUpdate("update users set phone='0900000002' where id=100001")).isInstanceOf(java.sql.SQLException.class);
            assertThatThrownBy(() -> sql.executeUpdate("update residents set relationship='HEAD' where id=100002")).isInstanceOf(java.sql.SQLException.class);
            try (var rows=sql.executeQuery("select request_type,status,resident_id,reason from residence_requests")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isEqualTo("UPDATE_RESIDENT");
                assertThat(rows.getString(2)).isEqualTo("PENDING");
                assertThat(rows.getLong(3)).isEqualTo(100001L);
                assertThat(rows.getString(4)).isEqualTo("Legacy pending update");
            }
            // B15 is the current schema; it must match the historical upgrade path.
            try (var baseline = DriverManager.getConnection(System.getenv("TEST_DB_URL"), user, password)) {
                assertThat(schemaColumns(baseline)).isEqualTo(schemaColumns(connection));
                assertThat(schemaKeys(baseline)).isEqualTo(schemaKeys(connection));
            }
        }
    }

    private java.util.List<String> schemaColumns(java.sql.Connection connection) throws Exception {
        return rows(connection, "select table_name,column_name,column_type,is_nullable,coalesce(column_default,'<NULL>'),extra,generation_expression from information_schema.columns where table_schema=database() and table_name <> 'flyway_schema_history' order by table_name,ordinal_position");
    }

    private java.util.List<String> schemaKeys(java.sql.Connection connection) throws Exception {
        return rows(connection, "select table_name,index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name <> 'flyway_schema_history' order by table_name,index_name,seq_in_index");
    }

    private java.util.List<String> rows(java.sql.Connection connection, String query) throws Exception {
        var result = new java.util.ArrayList<String>();
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(query)) {
            while (rows.next()) {
                var values = new java.util.ArrayList<String>();
                for (int i=1; i<=rows.getMetaData().getColumnCount(); i++) values.add(rows.getString(i));
                result.add(String.join("|",values));
            }
        }
        return result;
    }
}
