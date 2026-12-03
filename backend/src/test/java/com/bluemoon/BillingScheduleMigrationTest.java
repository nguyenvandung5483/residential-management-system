package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="SCHEDULE_MIGRATION_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="SCHEDULE_BASELINE_TEST_DB_URL",matches=".+")
class BillingScheduleMigrationTest {
    @TempDir Path files;
    @Test void preservesV18DataAndMatchesFreshB19WithConstraints() throws Exception {
        String upgrade=System.getenv("SCHEDULE_MIGRATION_TEST_DB_URL"), fresh=System.getenv("SCHEDULE_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)) {
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)) { assertThat(rows(c,"select table_name from information_schema.tables where table_schema=database()")).isEmpty(); }
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("upgrade")), clean=Files.createDirectory(files.resolve("fresh"));
        copy("B18__database.sql",old); copy("V19__billing_schedule_versions.sql",old); copy("B19__database.sql",clean);
        flyway(upgrade,old).target("18").load().migrate();
        try(var c=connect(upgrade);var sql=c.createStatement()) {
            seed(sql);
            var before=rows(c,"select * from fee_periods order by id");
            flyway(upgrade,old).load().migrate();
            assertThat(flyway(upgrade,old).load().migrate().migrationsExecuted).isZero();
            assertThat(rows(c,"select * from fee_periods order by id")).isEqualTo(before);
            assertThat(rows(c,"select * from billing_schedule_versions")).isEmpty();
            assertThat(rows(c,"select * from fee_period_schedules")).isEmpty();
            assertThat(rows(c,"select id,latest_version_id from billing_schedule_state")).containsExactly("1|<NULL>");
        }
        flyway(fresh,clean).load().migrate();
        try(var a=connect(upgrade);var b=connect(fresh);var sql=b.createStatement()) {
            seed(sql);
            for(String query:List.of(
                "select table_name,column_name,column_type,is_nullable,coalesce(column_default,'<NULL>') from information_schema.columns where table_schema=database() and table_name in ('billing_schedule_state','billing_schedule_versions','fee_period_schedules') order by table_name,ordinal_position",
                "select table_name,index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name in ('billing_schedule_state','billing_schedule_versions','fee_period_schedules') order by table_name,index_name,seq_in_index",
                "select table_name,constraint_name,referenced_table_name,delete_rule,update_rule from information_schema.referential_constraints where constraint_schema=database() and table_name in ('billing_schedule_state','billing_schedule_versions','fee_period_schedules') order by table_name,constraint_name")) assertThat(rows(a,query)).isEqualTo(rows(b,query));
            verifyConstraints(a);verifyConstraints(b);
        }
    }
    void seed(Statement sql) throws SQLException {
        sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100001,'schedule_sentinel','test-only','Keep User','ADMIN',true,0,now(6),now(6))");
        sql.executeUpdate("insert into fee_periods(id,year,month,created_by) values(100001,2027,2,100001)");
    }
    void verifyConstraints(Connection c) throws SQLException {
        try(var sql=c.createStatement()) {
            String insert="insert into billing_schedule_versions(effective_year,effective_month,issue_day,due_day,collection_wait_days,notification_channel,created_by) values";
            for(String values:List.of("(2027,0,1,20,0,'IN_APP',100001)","(2027,2,0,20,0,'IN_APP',100001)","(2027,2,20,10,0,'IN_APP',100001)","(2027,2,1,20,-1,'IN_APP',100001)","(2027,2,1,20,0,'EMAIL',100001)","(2027,2,1,20,0,'IN_APP',999999)"))
                assertThatThrownBy(()->sql.executeUpdate(insert+values)).isInstanceOf(SQLException.class);
            sql.executeUpdate("insert into billing_schedule_versions(id,effective_year,effective_month,issue_day,due_day,collection_wait_days,notification_channel,created_by) values(100001,2027,2,1,28,0,'IN_APP',100001)");
            sql.executeUpdate("insert into fee_period_schedules(fee_period_id,schedule_version_id,issue_date,due_date,reminder_from_date,collection_from_date,finalized_by) values(100001,100001,'2027-02-01','2027-02-28','2027-03-01','2027-03-01',100001)");
            for(String query:List.of("delete from fee_periods where id=100001","delete from billing_schedule_versions where id=100001","update fee_period_schedules set due_date='2027-01-01' where fee_period_id=100001","insert into billing_schedule_state(id) values(2)")) assertThatThrownBy(()->sql.executeUpdate(query)).isInstanceOf(SQLException.class);
        }
    }
    void copy(String name,Path dir) throws Exception { try(var in=getClass().getResourceAsStream("/db/migration/"+name)) { assertThat(in).isNotNull();Files.copy(in,dir.resolve(name)); } }
    org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url,Path dir) { return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")).locations("filesystem:"+dir.toAbsolutePath()); }
    Connection connect(String url) throws SQLException { return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")); }
    List<String> rows(Connection c,String query) throws SQLException {
        var out=new ArrayList<String>();try(var sql=c.createStatement();var r=sql.executeQuery(query)) { while(r.next()) { var parts=new ArrayList<String>();for(int i=1;i<=r.getMetaData().getColumnCount();i++)parts.add(Objects.toString(r.getString(i),"<NULL>"));out.add(String.join("|",parts)); } }return out;
    }
}
