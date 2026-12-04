package com.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RECEIPT_MIGRATION_TEST_DB_URL",matches=".+")
@EnabledIfEnvironmentVariable(named="RECEIPT_BASELINE_TEST_DB_URL",matches=".+")
class ReceiptMigrationTest {
    @TempDir Path files;
    Connection connect(String url)throws Exception{return DriverManager.getConnection(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));}
    Flyway flyway(String url,Path dir){return Flyway.configure().dataSource(url,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"))
            .locations("filesystem:"+dir.toAbsolutePath()).cleanDisabled(true).load();}
    void copy(String file,Path dir)throws Exception{try(var in=getClass().getResourceAsStream("/db/migration/"+file)){assertThat(in).isNotNull();Files.copy(in,dir.resolve(file));}}
    List<String> rows(Connection c,String sql)throws Exception{
        var result=new ArrayList<String>();try(var s=c.createStatement();var r=s.executeQuery(sql)){
            while(r.next()){var cols=new ArrayList<String>();for(int n=1;n<=r.getMetaData().getColumnCount();n++)cols.add(Objects.toString(r.getString(n),"NULL"));result.add(String.join("|",cols));}}
        return result;
    }
    @Test void upgradesV25WithoutChangingInvoicesAndMatchesFreshB26AndEnforcesReceiptConstraints()throws Exception{
        String upgrade=System.getenv("RECEIPT_MIGRATION_TEST_DB_URL"),fresh=System.getenv("RECEIPT_BASELINE_TEST_DB_URL");
        for(String url:List.of(upgrade,fresh)){
            TestDatabaseGuard.validateTestUrl(url,System.getenv("DB_URL"));TestDatabaseGuard.validateTestUrl(url,System.getenv("TEST_DB_URL"));
            try(var c=connect(url)){assertThat(rows(c,"SHOW TABLES")).isEmpty();}
        }
        TestDatabaseGuard.validateTestUrl(upgrade,fresh);
        Path old=Files.createDirectory(files.resolve("old")),clean=Files.createDirectory(files.resolve("clean"));
        copy("B25__database.sql",old);flyway(upgrade,old).migrate();
        List<String> before;
        try(var c=connect(upgrade)){InvoiceTestFixtures.seed(c);try(var s=c.createStatement()){
            s.executeUpdate("INSERT INTO invoices(invoice_no,apartment_id,household_id,fee_period_id,responsible_user_id,apartment_code_snapshot,apartment_area_snapshot,payer_name_snapshot,total_amount,issued_by,issued_at) VALUES('RECEIPT-MIGRATION',100001,100001,100001,100002,'OLD',80,'Old payer',960000,100001,'2026-12-01')");
        }before=rows(c,"SELECT * FROM invoices");}
        copy("V26__receipts.sql",old);flyway(upgrade,old).migrate();assertThat(flyway(upgrade,old).migrate().migrationsExecuted).isZero();
        copy("B26__database.sql",clean);flyway(fresh,clean).migrate();
        try(var a=connect(upgrade);var b=connect(fresh)){
            assertThat(rows(a,"SELECT * FROM invoices")).isEqualTo(before);
            for(String sql:List.of(
                    "SELECT table_name,column_name,column_type,is_nullable,COALESCE(column_default,'NULL') FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,ordinal_position",
                    "SELECT table_name,index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name<>'flyway_schema_history' ORDER BY table_name,index_name,seq_in_index",
                    "SELECT constraint_name,check_clause FROM information_schema.check_constraints WHERE constraint_schema=DATABASE() ORDER BY constraint_name"))
                assertThat(rows(a,sql)).isEqualTo(rows(b,sql));
            try(var s=a.createStatement()){
                String columns="receipt_code,receipt_type,payment_method,invoice_id,donation_campaign_id,household_id,apartment_id,payer_user_id,payer_name_snapshot,apartment_code_snapshot,title_snapshot,items_snapshot,amount,confirmed_by,confirmed_by_name_snapshot,payment_channel,request_id,source_transaction_id,paid_at";
                String insert="INSERT INTO receipts("+columns+") VALUES ";
                String data="'INVOICE','CASH',1,NULL,100001,100001,100002,'Payer','OLD','Period',JSON_ARRAY(JSON_OBJECT('name','Fee')),960000,100001,'Issuer','CASH_COUNTER','request-1',NULL,'2026-12-04'";
                assertThatThrownBy(()->s.executeUpdate(insert+"('WRONG',"+data.replace("960000","959999")+")")).isInstanceOf(SQLException.class);
                s.executeUpdate(insert+"('FIRST',"+data+")");
                assertThatThrownBy(()->s.executeUpdate(insert+"('SECOND',"+data.replace("request-1","request-2")+")")).isInstanceOf(SQLException.class);
                String donation="'DONATION','CASH',NULL,42,100001,100001,100002,'Payer','OLD','Donation',JSON_ARRAY(JSON_OBJECT('name','Donation')),100000,100001,'Issuer','CASH_COUNTER',";
                for(int n=1;n<=2;n++)s.executeUpdate(insert+"('DONATE-"+n+"',"+donation+"'donation-"+n+"',NULL,'2026-12-04')");
                assertThat(rows(a,"SELECT id FROM receipts WHERE receipt_type='DONATION'")).hasSize(2);
                assertThatThrownBy(()->s.executeUpdate(insert+"('NO-CAMPAIGN',"+donation.replace(",42,",",NULL,")+"'donation-3',NULL,'2026-12-04')")).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->s.executeUpdate("DELETE FROM invoices")).isInstanceOf(SQLException.class);
                assertThatThrownBy(()->s.executeUpdate(insert+"('REUSED-REQUEST',"+donation+"'request-1',NULL,'2026-12-04')")).isInstanceOf(SQLException.class);
                String qr=donation.replace("'CASH'","'QR'").replace("100001,'Issuer','CASH_COUNTER'","NULL,NULL,'BANK_X'");
                s.executeUpdate(insert+"('QR-1',"+qr+"'qr-1','real-bank-tx','2026-12-04')");
                assertThatThrownBy(()->s.executeUpdate(insert+"('QR-2',"+qr+"'qr-2','real-bank-tx','2026-12-04')")).isInstanceOf(SQLException.class);
            }
        }
    }
}
