package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="INVOICE_MIGRATION_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="INVOICE_BASELINE_TEST_DB_URL",matches=".+")
class InvoiceSchemaMigrationTest {
    @TempDir Path files;
    @Test void upgradesWithoutLosingHistoryAndEnforcesInvoiceConstraintsOnBothPaths() throws Exception {
        String upgrade=System.getenv("INVOICE_MIGRATION_TEST_DB_URL"), fresh=System.getenv("INVOICE_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)) {
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));
            TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)){assertThat(rows(c,"SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()")).isEmpty();}
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("upgrade")), clean=Files.createDirectory(files.resolve("baseline"));
        copy("B23__database.sql",old);copy("V24__invoices_and_invoice_items.sql",old);copy("B24__database.sql",clean);
        flyway(upgrade,old).target("23").load().migrate();
        try(var c=connect(upgrade)) {
            InvoiceTestFixtures.seed(c);
            var before=new HashMap<String,List<String>>();
            for(String table:List.of("users","apartments","households","residents","residence_registrations","fee_types","fee_periods","period_fee_items"))before.put(table,rows(c,"SELECT * FROM "+table+" ORDER BY id"));
            flyway(upgrade,old).load().migrate();
            assertThat(flyway(upgrade,old).load().migrate().migrationsExecuted).isZero();
            for(var entry:before.entrySet())assertThat(rows(c,"SELECT * FROM "+entry.getKey()+" ORDER BY id")).as(entry.getKey()).isEqualTo(entry.getValue());
            assertThat(rows(c,"SELECT COUNT(*) FROM invoices")).containsExactly("0");
            assertThat(rows(c,"SELECT COUNT(*) FROM invoice_items")).containsExactly("0");
        }
        flyway(fresh,clean).load().migrate();
        try(var a=connect(upgrade);var b=connect(fresh)) {
            InvoiceTestFixtures.seed(b);
            for(String query:List.of(
                "SELECT table_name,column_name,column_type,is_nullable,COALESCE(column_default,'<NULL>'),extra FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,ordinal_position",
                "SELECT table_name,index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,index_name,seq_in_index",
                "SELECT table_name,constraint_name,referenced_table_name,delete_rule,update_rule FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE() ORDER BY table_name,constraint_name",
                "SELECT constraint_name,check_clause FROM information_schema.check_constraints WHERE constraint_schema=DATABASE() ORDER BY constraint_name"))assertThat(rows(a,query)).isEqualTo(rows(b,query));
            constraints(a);constraints(b);
        }
    }
    String invoice(long id,String no,long apartment,long household,long period) {
        return "INSERT INTO invoices(id,invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES("+id+",'"+no+"',"+apartment+","+household+","+period+",100002,'INV-01',80.00,'Original payer',960000,100001,'2027-01-01 09:00:00.123456')";
    }
    void constraints(Connection c) throws Exception {try(var s=c.createStatement()) {
        s.executeUpdate(invoice(100001,"INV-TEST-1",100001,100001,100001));
        assertThat(rows(c,"SELECT status,total_amount FROM invoices WHERE id=100001")).containsExactly("UNPAID|960000");
        reject(s,invoice(100002,"INV-TEST-2",100001,100002,100001),"uk_invoices_apartment_period");
        reject(s,invoice(100002,"INV-TEST-1",100002,100003,100001),"uk_invoices_no");
        reject(s,invoice(100002,"INV-WRONG-HOUSE",100002,100001,100001),"fk_invoices_household_apartment");
        reject(s,invoice(100002,"INV-MISSING-APT",999999,100001,100001),"fk_invoices_apartment");
        reject(s,invoice(100002,"INV-MISSING-HOUSE",100002,999999,100001),"fk_invoices_household_apartment");
        reject(s,invoice(100002,"INV-MISSING-PERIOD",100002,100003,999999),"fk_invoices_period");
        for(String field:List.of("responsible_user_id","issued_by")) reject(s,"UPDATE invoices SET "+field+"=999999 WHERE id=100001",field.equals("issued_by")?"fk_invoices_issuer":"fk_invoices_responsible");
        for(String field:List.of("invoice_no","apartment_id","household_id","fee_period_id","responsible_user_id","apartment_code_snapshot","apartment_area_snapshot","payer_name_snapshot","total_amount","issued_by","issued_at","status"))assertThatThrownBy(()->s.executeUpdate("UPDATE invoices SET "+field+"=NULL WHERE id=100001")).isInstanceOf(SQLException.class);
        for(String assignment:List.of("invoice_no=' '","apartment_code_snapshot=' '","payer_name_snapshot=' '","apartment_area_snapshot=0","apartment_area_snapshot=-1","total_amount=0","total_amount=-1"))assertThatThrownBy(()->s.executeUpdate("UPDATE invoices SET "+assignment+" WHERE id=100001")).isInstanceOf(SQLException.class);
        for(String state:List.of("DRAFT","CANCELLED","OVERDUE","PENDING",""))assertThatThrownBy(()->s.executeUpdate("UPDATE invoices SET status='"+state+"' WHERE id=100001")).isInstanceOf(SQLException.class);
        s.executeUpdate("UPDATE invoices SET status='PAID' WHERE id=100001");
        assertThat(rows(c,"SELECT status FROM invoices")).containsExactly("PAID");
        s.executeUpdate("UPDATE invoices SET status='UNPAID' WHERE id=100001");
        // The same apartment in another period, and another apartment in this period, are allowed.
        s.executeUpdate(invoice(100002,"INV-TEST-2",100001,100002,100002));
        s.executeUpdate(invoice(100003,"INV-TEST-3",100002,100003,100001));
        s.executeUpdate("INSERT INTO invoice_items(id,invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) VALUES(100001,100001,100001,'Old service','VND/M2/MONTH',80,5000,400000),(100002,100001,100002,'Old management','VND/M2/MONTH',80,7000,560000)");
        reject(s,"INSERT INTO invoice_items(invoice_id,fee_type_id,fee_name_snapshot,unit_snapshot,area_snapshot,unit_price_snapshot,amount) VALUES(100001,100001,'Duplicate','VND/M2/MONTH',80,5000,400000)","uk_invoice_items_invoice_type");
        reject(s,"UPDATE invoice_items SET invoice_id=999999 WHERE id=100001","fk_invoice_items_invoice");
        reject(s,"UPDATE invoice_items SET fee_type_id=999999 WHERE id=100001","fk_invoice_items_type");
        for(String field:List.of("invoice_id","fee_type_id","fee_name_snapshot","unit_snapshot","area_snapshot","unit_price_snapshot","amount"))assertThatThrownBy(()->s.executeUpdate("UPDATE invoice_items SET "+field+"=NULL WHERE id=100001")).isInstanceOf(SQLException.class);
        for(String assignment:List.of("fee_name_snapshot=' '","unit_snapshot='VND/HOUSEHOLD'","area_snapshot=0","area_snapshot=-1","unit_price_snapshot=0","unit_price_snapshot=-1","amount=0","amount=-1","amount=400001"))assertThatThrownBy(()->s.executeUpdate("UPDATE invoice_items SET "+assignment+" WHERE id=100001")).isInstanceOf(SQLException.class);
        s.executeUpdate("UPDATE invoice_items SET area_snapshot=1.00,unit_price_snapshot=1.50,amount=2 WHERE id=100001");
        assertThatThrownBy(()->s.executeUpdate("UPDATE invoice_items SET amount=1 WHERE id=100001")).isInstanceOf(SQLException.class);
        s.executeUpdate("UPDATE invoice_items SET area_snapshot=99999999.99,unit_price_snapshot=9999999999.99,amount=999999999899000000 WHERE id=100001");
        assertThat(rows(c,"SELECT amount FROM invoice_items WHERE id=100001")).containsExactly("999999999899000000");
        s.executeUpdate("UPDATE invoices SET total_amount=999999999999999999 WHERE id=100003");
        assertThat(rows(c,"SELECT total_amount FROM invoices WHERE id=100003")).containsExactly("999999999999999999");
        for(String query:List.of("DELETE FROM invoices WHERE id=100001","DELETE FROM apartments WHERE id=100001","DELETE FROM households WHERE id=100002","DELETE FROM fee_periods WHERE id=100001","DELETE FROM fee_types WHERE id=100002","DELETE FROM users WHERE id=100001","DELETE FROM users WHERE id=100002"))assertThatThrownBy(()->s.executeUpdate(query)).isInstanceOf(SQLException.class);
        // Current owner/source data changes must not rewrite responsibility or snapshots.
        s.executeUpdate("UPDATE users SET full_name='Renamed old payer' WHERE id=100002");
        s.executeUpdate("UPDATE apartments SET code='RENAMED',area=90 WHERE id=100001");
        s.executeUpdate("UPDATE fee_types SET name='Renamed service',active=FALSE WHERE id=100001");
        assertThat(rows(c,"SELECT responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot FROM invoices WHERE id=100001")).containsExactly("100002|INV-01|80.00|Original payer");
        assertThat(rows(c,"SELECT fee_name_snapshot FROM invoice_items WHERE id=100001")).containsExactly("Old service");
    }}
    void reject(Statement s,String query,String constraint){assertThatThrownBy(()->s.executeUpdate(query)).isInstanceOf(SQLException.class).hasMessageContaining(constraint);}
    void copy(String name,Path dir)throws Exception{try(var in=getClass().getResourceAsStream("/db/migration/"+name)){assertThat(in).isNotNull();Files.copy(in,dir.resolve(name));}}
    org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url,Path dir){return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD")).locations("filesystem:"+dir.toAbsolutePath()).cleanDisabled(true);}
    Connection connect(String url)throws SQLException{return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));}
    List<String> rows(Connection c,String query)throws SQLException{var out=new ArrayList<String>();try(var s=c.createStatement();var r=s.executeQuery(query)){while(r.next()){var parts=new ArrayList<String>();for(int i=1;i<=r.getMetaData().getColumnCount();i++)parts.add(Objects.toString(r.getString(i),"<NULL>"));out.add(String.join("|",parts));}}return out;}
}
