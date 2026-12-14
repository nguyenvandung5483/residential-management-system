package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="INDEPENDENT_MIGRATION_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="INDEPENDENT_BASELINE_TEST_DB_URL",matches=".+")
class FeePeriodIndependentDatesMigrationTest {
    @TempDir Path files;
    @Test void copiesKnownDeadlinesPreservingArchivedHistoryAndUnknownDates() throws Exception {
        String upgrade=System.getenv("INDEPENDENT_MIGRATION_TEST_DB_URL"), fresh=System.getenv("INDEPENDENT_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)) {
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)) { assertThat(rows(c,"select table_name from information_schema.tables where table_schema=database()")).isEmpty(); }
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("upgrade")), clean=Files.createDirectory(files.resolve("fresh"));
        copy("B21__database.sql",old); copy("V22__independent_fee_period_dates.sql",old); copy("B22__database.sql",clean);
        flyway(upgrade,old).target("21").load().migrate();
        try(var c=connect(upgrade);var sql=c.createStatement()) {
            seed(sql,true);
            var before=rows(c,"select id,year,month,status,pricing_locked_at,closed_at,created_by,created_at from fee_periods order by id");
            var schedule=rows(c,"select * from fee_period_schedules order by fee_period_id");
            var prices=rows(c,"select id,fee_period_id,fee_type_id,unit,unit_price,created_at from period_fee_items order by id");
            var history=rows(c,"select id,fee_period_id,revision,previous_end_date,new_end_date,reason,changed_by,changed_at from fee_period_timing_changes order by id");
            flyway(upgrade,old).load().migrate();
            assertThat(flyway(upgrade,old).load().migrate().migrationsExecuted).isZero();
            assertThat(rows(c,"select id,year,month,status,pricing_locked_at,closed_at,created_by,created_at from fee_periods order by id")).isEqualTo(before);
            assertThat(rows(c,"select * from fee_period_schedules order by fee_period_id")).isEqualTo(schedule);
            assertThat(rows(c,"select id,fee_period_id,fee_type_id,unit,unit_price,created_at from period_fee_items order by id")).isEqualTo(prices);
            assertThat(rows(c,"select collection_started_at,expected_end_date,timing_revision from fee_periods order by id")).containsExactly("<NULL>|2027-02-15|1","<NULL>|<NULL>|0");
            assertThat(rows(c,"select id,fee_period_id,revision,previous_end_date,new_end_date,reason,changed_by,changed_at from fee_period_timing_changes order by id")).isEqualTo(history);
            assertThat(rows(c,"select previous_due_date,new_due_date from fee_period_timing_changes")).containsExactly("<NULL>|<NULL>");
            assertThat(rows(c,"select due_date from fee_periods order by id")).containsExactly("2027-02-20","<NULL>");
            assertThat(rows(c,"select name from fee_periods order by id")).containsExactly("Existing name","Old closed");
            assertThat(rows(c,"select id,latest_version_id from billing_schedule_state")).containsExactly("1|<NULL>");
        }
        flyway(fresh,clean).load().migrate();
        try(var a=connect(upgrade);var b=connect(fresh);var sql=b.createStatement()) {
            seed(sql,true);
            for(String query:List.of(
                "select table_name,column_name,column_type,is_nullable,coalesce(column_default,'<NULL>') from information_schema.columns where table_schema=database() and table_name in ('fee_periods','fee_period_timing_changes') order by table_name,ordinal_position",
                "select table_name,index_name,non_unique,seq_in_index,column_name from information_schema.statistics where table_schema=database() and table_name in ('fee_periods','fee_period_timing_changes') order by table_name,index_name,seq_in_index",
                "select table_name,constraint_name,referenced_table_name,delete_rule,update_rule from information_schema.referential_constraints where constraint_schema=database() and table_name in ('fee_periods','fee_period_timing_changes') order by table_name,constraint_name")) assertThat(rows(a,query)).isEqualTo(rows(b,query));
            verifyConstraints(a);verifyConstraints(b);
        }
    }
    void seed(Statement sql,boolean named) throws SQLException {
        sql.executeUpdate("insert into users(id,username,password_hash,full_name,role,active,auth_version,created_at,updated_at) values(100001,'timing_sentinel','test-only','Keep User','ADMIN',true,0,now(6),now(6))");
        sql.executeUpdate(named ? "insert into fee_periods(id,year,month,created_by,name) values(100001,2027,2,100001,'Existing name')" : "insert into fee_periods(id,year,month,created_by) values(100001,2027,2,100001)");
        sql.executeUpdate(named ? "insert into fee_periods(id,year,month,created_by,name,status,closed_at) values(100002,2027,3,100001,'Old closed','CLOSED',now(6))" : "insert into fee_periods(id,year,month,created_by,status,closed_at) values(100002,2027,3,100001,'CLOSED',now(6))");
        sql.executeUpdate("insert into billing_schedule_versions(id,effective_year,effective_month,issue_day,due_day,collection_wait_days,notification_channel,created_by) values(100001,2027,2,1,20,3,'IN_APP',100001)");
        sql.executeUpdate("insert into fee_period_schedules(fee_period_id,schedule_version_id,issue_date,due_date,reminder_from_date,collection_from_date,finalized_by) values(100001,100001,'2027-02-01','2027-02-20','2027-02-21','2027-02-24',100001)");
        sql.executeUpdate("insert into fee_types(id,code,name) values(100001,'SERVICE','Keep service')");
        sql.executeUpdate("insert into period_fee_items(fee_period_id,fee_type_id,unit_price) values(100001,100001,123.45)");
        sql.executeUpdate("update fee_periods set expected_end_date='2027-02-15',timing_revision=1 where id=100001");
        sql.executeUpdate("insert into fee_period_timing_changes(fee_period_id,revision,previous_end_date,new_end_date,reason,changed_by) values(100001,1,'2027-02-14','2027-02-15','Legacy history',100001)");
    }
    void verifyConstraints(Connection c) throws SQLException {
        try(var sql=c.createStatement()) {
            for(String query:List.of("insert into fee_periods(year,month,created_by) values(2028,1,100001)","insert into fee_periods(year,month,created_by,name) values(2028,1,100001,'  ')","update period_fee_items set applicable=2 where fee_period_id=100001")) assertThatThrownBy(()->sql.executeUpdate(query)).isInstanceOf(SQLException.class);
            var prices=rows(c,"select unit_price from period_fee_items order by id");
            sql.executeUpdate("update period_fee_items set applicable=false where fee_period_id=100001");
            assertThat(rows(c,"select unit_price from period_fee_items order by id")).isEqualTo(prices);
            assertThat(rows(c,"select collection_started_at,pricing_locked_at from fee_periods where id=100002")).containsExactly("<NULL>|<NULL>");
        }
    }
    void copy(String name,Path dir) throws Exception { try(var in=getClass().getResourceAsStream("/db/migration/"+name)) { assertThat(in).isNotNull();Files.copy(in,dir.resolve(name)); } }
    org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url,Path dir) { return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")).locations("filesystem:"+dir.toAbsolutePath()); }
    Connection connect(String url) throws SQLException { return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")); }
    List<String> rows(Connection c,String query) throws SQLException {
        var out=new ArrayList<String>();try(var sql=c.createStatement();var r=sql.executeQuery(query)) { while(r.next()) { var parts=new ArrayList<String>();for(int i=1;i<=r.getMetaData().getColumnCount();i++)parts.add(Objects.toString(r.getString(i),"<NULL>"));out.add(String.join("|",parts)); } }return out;
    }
}
