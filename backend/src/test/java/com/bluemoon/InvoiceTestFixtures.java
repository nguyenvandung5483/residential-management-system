package com.bluemoon;

import java.sql.Connection;

final class InvoiceTestFixtures {
    private InvoiceTestFixtures() {}
    static void seed(Connection c) throws java.sql.SQLException {try(var s=c.createStatement()) {
        s.executeUpdate("INSERT INTO users(id,username,password_hash,full_name,role,created_at,updated_at) VALUES(100001,'invoice_admin','test-only','Issuer','ADMIN',NOW(6),NOW(6)),(100002,'invoice_old','test-only','Original payer','RESIDENT',NOW(6),NOW(6)),(100003,'invoice_new','test-only','New payer','RESIDENT',NOW(6),NOW(6)),(100004,'invoice_other','test-only','Other payer','RESIDENT',NOW(6),NOW(6))");
        s.executeUpdate("INSERT INTO apartments(id,code,floor,area,created_at,updated_at) VALUES(100001,'INV-01',1,80,NOW(6),NOW(6)),(100002,'INV-02',1,90,NOW(6),NOW(6))");
        s.executeUpdate("INSERT INTO households(id,apartment_id,user_id,move_in_date,move_out_date,created_at,updated_at) VALUES(100001,100001,100002,'2020-01-01','2026-01-01',NOW(6),NOW(6)),(100002,100001,100003,'2026-01-02',NULL,NOW(6),NOW(6)),(100003,100002,100004,'2026-01-02',NULL,NOW(6),NOW(6))");
        s.executeUpdate("INSERT INTO residents(id,household_id,full_name,birth_date,gender,identity_number,relationship,active,created_at,updated_at) VALUES(100001,100001,'Historical resident','1980-01-01','MALE','099999100001','HEAD',FALSE,NOW(6),NOW(6))");
        s.executeUpdate("INSERT INTO residence_registrations(resident_id,household_id,registration_type,start_date,end_date,reason,registered_by,status) VALUES(100001,100001,'PERMANENT_RESIDENCE','2020-01-01','2026-01-01','Preserve history',100001,'ENDED')");
        s.executeUpdate("INSERT INTO fee_types(id,code,name) VALUES(100001,'SERVICE','Service snapshot'),(100002,'MANAGEMENT','Management snapshot')");
        s.executeUpdate("INSERT INTO fee_periods(id,year,month,name,created_by,due_date,expected_end_date) VALUES(100001,2027,1,'Existing period',100001,'2027-01-20','2027-01-31'),(100002,2027,2,'Other period',100001,'2027-02-20','2027-02-28')");
        s.executeUpdate("INSERT INTO period_fee_items(fee_period_id,fee_type_id,unit_price) VALUES(100001,100001,5000.00)");
    }}
}
