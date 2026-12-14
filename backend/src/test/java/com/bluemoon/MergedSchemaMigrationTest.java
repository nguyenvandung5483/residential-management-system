package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MERGE_UPGRADE_TEST_DB_URL", matches=".+")
@EnabledIfEnvironmentVariable(named="MERGE_BASELINE_TEST_DB_URL", matches=".+")
class MergedSchemaMigrationTest {
    @TempDir Path files;
    @Test void upgradesBillingPreservingDataAndMatchesCombinedBaseline() throws Exception {
        String upgrade=System.getenv("MERGE_UPGRADE_TEST_DB_URL"), fresh=System.getenv("MERGE_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)) {
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)) { assertThat(rows(c,"SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()")).isEmpty(); }
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("upgrade")), clean=Files.createDirectory(files.resolve("baseline"));
        for(String name:List.of("B22__database.sql","V23__residence_registrations_and_requests.sql")) copy(name,old);
        copy("B23__database.sql",clean);
        flyway(upgrade,old).target("22").load().migrate();
        try(var c=connect(upgrade);var sql=c.createStatement()) {
            sql.executeUpdate("INSERT INTO users(id,username,password_hash,full_name,role,created_at,updated_at) VALUES(990001,'merge_sentinel','test-only','Merge sentinel','ADMIN',NOW(6),NOW(6))");
            sql.executeUpdate("INSERT INTO fee_types(id,code,name) VALUES(990001,'SERVICE','Preserved service')");
            sql.executeUpdate("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(990001,2099,1,'Preserved period',990001,'2099-01-20','2099-01-31')");
            sql.executeUpdate("INSERT INTO period_fee_items(fee_period_id,fee_type_id,unit_price) VALUES(990001,990001,123.45)");
            var before=rows(c,"SELECT p.id,p.name,p.due_date,p.expected_end_date,i.unit_price FROM fee_periods p JOIN period_fee_items i ON i.fee_period_id=p.id");
            flyway(upgrade,old).load().migrate();
            assertThat(rows(c,"SELECT p.id,p.name,p.due_date,p.expected_end_date,i.unit_price FROM fee_periods p JOIN period_fee_items i ON i.fee_period_id=p.id")).isEqualTo(before);
            assertThat(rows(c,"SELECT username FROM users WHERE id=990001")).containsExactly("merge_sentinel");
            assertThat(flyway(upgrade,old).load().migrate().migrationsExecuted).isZero();
        }
        flyway(fresh,clean).load().migrate();
        try(var a=connect(upgrade);var b=connect(fresh)) {
            for(String query:List.of(
                "SELECT table_name,column_name,column_type,is_nullable,COALESCE(column_default,'<NULL>') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,ordinal_position",
                "SELECT table_name,index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,index_name,seq_in_index",
                "SELECT table_name,constraint_name,referenced_table_name,delete_rule,update_rule FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE() ORDER BY table_name,constraint_name")) assertThat(rows(a,query)).isEqualTo(rows(b,query));
            assertThat(rows(a,"SELECT COUNT(*) FROM residence_registrations")).containsExactly("0");
            assertThat(rows(a,"SELECT column_type FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='residence_requests' AND column_name='request_type'").get(0)).contains("TEMPORARY_ABSENCE","MOVE_OUT_HOUSEHOLD");
        }
    }
    void copy(String name,Path dest) throws Exception {try(var in=getClass().getResourceAsStream("/db/migration/"+name)){assertThat(in).isNotNull();Files.copy(in,dest.resolve(name));}}
    org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url,Path dir){return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")).locations("filesystem:"+dir.toAbsolutePath()).cleanDisabled(true);}
    Connection connect(String url) throws SQLException{return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));}
    List<String> rows(Connection c,String query) throws SQLException {var result=new ArrayList<String>();try(var sql=c.createStatement();var rs=sql.executeQuery(query)){while(rs.next()){var parts=new ArrayList<String>();for(int i=1;i<=rs.getMetaData().getColumnCount();i++)parts.add(Objects.toString(rs.getString(i),"<NULL>"));result.add(String.join("|",parts));}}return result;}
}
