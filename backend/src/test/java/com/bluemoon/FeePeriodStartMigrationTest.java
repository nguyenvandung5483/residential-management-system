package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="START_MIGRATION_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="START_BASELINE_TEST_DB_URL",matches=".+")
class FeePeriodStartMigrationTest {
    @TempDir Path files;
    Connection connect(String url)throws Exception{return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));}
    Flyway flyway(String url,Path dir){return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"))
            .locations("filesystem:"+dir.toAbsolutePath()).cleanDisabled(true).load();}
    void copy(String file,Path dir)throws Exception{try(var in=getClass().getResourceAsStream("/db/migration/"+file)){assertThat(in).isNotNull();Files.copy(in,dir.resolve(file));}}
    List<String> rows(Connection c,String sql)throws Exception {
        var result=new ArrayList<String>();try(var s=c.createStatement();var r=s.executeQuery(sql)){
            while(r.next()){var columns=new ArrayList<String>();for(int n=1;n<=r.getMetaData().getColumnCount();n++)columns.add(Objects.toString(r.getString(n),"NULL"));result.add(String.join("|",columns));}}
        return result;
    }
    @Test void upgradesV24PreservingHistoryAndMatchesFreshB25WithConstraints()throws Exception {
        String upgrade=System.getenv("START_MIGRATION_TEST_DB_URL"),fresh=System.getenv("START_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)) {
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)){assertThat(rows(c,"SHOW TABLES")).isEmpty();}
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("old")),clean=Files.createDirectory(files.resolve("clean"));
        copy("B24__database.sql",old);flyway(upgrade,old).migrate();
        try(var c=connect(upgrade)){InvoiceTestFixtures.seed(c);}
        var before=new HashMap<String,List<String>>();
        try(var c=connect(upgrade)){for(String table:List.of("users","apartments","households","residents","fee_types","fee_periods","period_fee_items"))before.put(table,rows(c,"SELECT * FROM "+table+" ORDER BY id"));}
        copy("V25__collection_start_and_payment_notifications.sql",old);flyway(upgrade,old).migrate();
        assertThat(flyway(upgrade,old).migrate().migrationsExecuted).isZero();
        copy("B25__database.sql",clean);flyway(fresh,clean).migrate();
        try(var a=connect(upgrade);var b=connect(fresh)) {
            for(var entry:before.entrySet())assertThat(rows(a,"SELECT * FROM "+entry.getKey()+" ORDER BY id")).isEqualTo(entry.getValue());
            for(String sql:List.of(
                    "SELECT table_name,column_name,column_type,is_nullable,COALESCE(column_default,'NULL') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,ordinal_position",
                    "SELECT table_name,index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,index_name,seq_in_index",
                    "SELECT constraint_name,check_clause FROM information_schema.check_constraints WHERE constraint_schema=DATABASE() ORDER BY constraint_name"))
                assertThat(rows(a,sql)).isEqualTo(rows(b,sql));
            try(var s=a.createStatement()) {
                s.executeUpdate("INSERT INTO invoices(invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES('START-MIGRATION',100001,100001,100001,100002,'INV-01',80,'Historical payer',960000,100001,'2026-12-01 00:00:00')");
                s.executeUpdate("INSERT INTO payment_notifications(invoice_id,recipient_user_id,period_name,invoice_no,amount,due_date,message,created_at) SELECT id,responsible_user_id,'Period',invoice_no,total_amount,'2027-01-20','Payment requested',issued_at FROM invoices");
                assertThatThrownBy(()->s.executeUpdate("INSERT INTO payment_notifications(invoice_id,recipient_user_id,period_name,invoice_no,amount,due_date,message,created_at) SELECT invoice_id,recipient_user_id,period_name,invoice_no,amount,due_date,message,created_at FROM payment_notifications")).isInstanceOf(SQLException.class).hasMessageContaining("uk_payment_notification_invoice");
                assertThatThrownBy(()->s.executeUpdate("UPDATE payment_notifications SET recipient_user_id=999999")).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->s.executeUpdate("UPDATE payment_notifications SET channel='EMAIL'")).isInstanceOf(SQLException.class);
                s.executeUpdate("INSERT INTO fee_period_start_results VALUES(100001,'2026-12-01',1,1,960000)");
                assertThatThrownBy(()->s.executeUpdate("UPDATE fee_period_start_results SET skipped_apartment_count=-1")).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->s.executeUpdate("DELETE FROM invoices")).isInstanceOf(SQLException.class);
            }
        }
    }
}
