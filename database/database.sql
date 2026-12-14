-- BlueMoon: schema HIEN TAI duy nhat, tuong duong migrations V1-V40.
-- Backend dong goi file nay thanh Flyway baseline B40 khi build.
-- Dung cho database MOI. Database da co Flyway history tiep tuc dung migration nang cap.
-- Khong import file nay len database dang co du lieu; khong chua seed tai khoan/du lieu ca nhan.
-- Thiet ke muc tieu va cac module chua trien khai: BlueMoon_v1.0_Codex_Spec.md.


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `full_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `role` enum('ADMIN','STAFF','RESIDENT') COLLATE utf8mb4_unicode_ci NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `auth_version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `email` varchar(254) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  CONSTRAINT `ck_resident_account_phone` CHECK (((`role` in (_utf8mb4'ADMIN',_utf8mb4'STAFF')) or (`phone` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account_management_lock` (
  `id` tinyint NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_account_management_singleton` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apartments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `floor` int NOT NULL,
  `area` decimal(10,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apartments_code` (`code`),
  KEY `ix_apartments_floor` (`floor`),
  CONSTRAINT `ck_apartments_area` CHECK ((`area` > 0)),
  CONSTRAINT `ck_apartments_floor` CHECK ((`floor` between 1 and 30))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `households` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apartment_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `move_in_date` date NOT NULL,
  `move_out_date` date DEFAULT NULL,
  `current_apartment_id` bigint GENERATED ALWAYS AS ((case when (`move_out_date` is null) then `apartment_id` else NULL end)) STORED,
  `note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_households_user` (`user_id`),
  UNIQUE KEY `uk_households_current_apartment` (`current_apartment_id`),
  KEY `ix_households_apartment_dates` (`apartment_id`,`move_in_date`,`move_out_date`),
  CONSTRAINT `fk_households_apartment` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`),
  CONSTRAINT `fk_households_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_households_dates` CHECK (((`move_out_date` is null) or (`move_out_date` >= `move_in_date`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `residents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `full_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `birth_date` date NOT NULL,
  `gender` enum('MALE','FEMALE','OTHER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `relationship` varchar(60) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `identity_number` varchar(12) COLLATE utf8mb4_unicode_ci NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `active_head_household_id` bigint GENERATED ALWAYS AS ((case when ((`active` = true) and (`relationship` = _utf8mb4'HEAD')) then `household_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_residents_active_head` (`active_head_household_id`),
  KEY `ix_residents_full_name` (`full_name`),
  KEY `ix_residents_household_active` (`household_id`,`active`),
  UNIQUE KEY `uk_residents_identity_number` (`identity_number`),
  CONSTRAINT `ck_resident_identity` CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c')),
  CONSTRAINT `fk_residents_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `legacy_contact_archive` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `source_type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_id` bigint NOT NULL,
  `email` varchar(254) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `archived_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `residence_requests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `resident_id` bigint DEFAULT NULL,
  `request_type` enum('UPDATE_RESIDENT','ADD_RESIDENT') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT',
  `request_data` json NOT NULL,
  `before_snapshot` json NOT NULL,
  `reason` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('PENDING','APPROVED','REJECTED','CANCELLED') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `requested_by` bigint NOT NULL,
  `reviewed_by` bigint DEFAULT NULL,
  `review_note` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reviewed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_contact_request_resident` (`resident_id`),
  KEY `fk_contact_request_requester` (`requested_by`),
  KEY `fk_contact_request_reviewer` (`reviewed_by`),
  KEY `ix_contact_requests_household_status` (`household_id`,`status`,`created_at`),
  CONSTRAINT `fk_contact_request_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `fk_contact_request_requester` FOREIGN KEY (`requested_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_contact_request_resident` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`),
  CONSTRAINT `fk_contact_request_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


-- Du lieu ky thuat bat buoc; du lieu nghiep vu va tai khoan do ung dung tao.
INSERT INTO account_management_lock(id) VALUES (1);

CREATE TABLE residence_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NULL,
    household_id BIGINT NULL,
    apartment_id BIGINT NULL,
    event_type ENUM('MOVE_IN','MOVE_OUT','TRANSFER_HOUSEHOLD','TRANSFER_APARTMENT','UPDATE','CHANGE_REPRESENTATIVE','REGISTER_RESIDENCE','END_REGISTRATION') NOT NULL,
    effective_date DATE NOT NULL,
    effective_at DATETIME(6) NULL,
    reason VARCHAR(500) NOT NULL,
    before_snapshot JSON NULL,
    after_snapshot JSON NULL,
    recorded_by BIGINT NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_residence_events_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_residence_events_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_residence_events_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_residence_events_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    CONSTRAINT ck_residence_events_subject CHECK (resident_id IS NOT NULL OR household_id IS NOT NULL OR apartment_id IS NOT NULL),
    INDEX ix_residence_events_household_date (household_id,effective_date),
    INDEX ix_residence_events_apartment_date (apartment_id,effective_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE residence_effective_time_confirmations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    residence_event_id BIGINT NOT NULL,
    effective_at DATETIME(6) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    confirmed_by BIGINT NOT NULL,
    confirmed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_residence_time_confirmation UNIQUE (residence_event_id),
    CONSTRAINT fk_residence_time_event FOREIGN KEY (residence_event_id) REFERENCES residence_events(id),
    CONSTRAINT fk_residence_time_actor FOREIGN KEY (confirmed_by) REFERENCES users(id)
);


-- Additive only: existing residence/account data is untouched. No fixed prices or seeds.
CREATE TABLE fee_types (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    calculation_method ENUM('BY_AREA') NOT NULL DEFAULT 'BY_AREA',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_fee_types_code UNIQUE (code),
    CONSTRAINT uk_fee_types_name UNIQUE (name),
    CONSTRAINT ck_fee_types_code CHECK (code IN ('SERVICE', 'MANAGEMENT')),
    CONSTRAINT ck_fee_types_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT ck_fee_types_method CHECK (calculation_method = 'BY_AREA'),
    CONSTRAINT ck_fee_types_active CHECK (active IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Additive schema only; no tariffs, periods, invoices, settings or residence changes are seeded.
CREATE TABLE fee_periods (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    year SMALLINT NOT NULL,
    month TINYINT NOT NULL,
    status ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN',
    pricing_locked_at DATETIME(6) NULL,
    closed_at DATETIME(6) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_fee_periods_year_month UNIQUE (year, month),
    CONSTRAINT fk_fee_periods_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_fee_periods_year CHECK (year BETWEEN 1 AND 9999),
    CONSTRAINT ck_fee_periods_month CHECK (month BETWEEN 1 AND 12),
    CONSTRAINT ck_fee_periods_closed CHECK ((status = 'OPEN' AND closed_at IS NULL) OR (status = 'CLOSED' AND closed_at IS NOT NULL)),
    INDEX ix_fee_periods_status_month (status, year, month),
    INDEX ix_fee_periods_creator (created_by),
    INDEX ix_fee_periods_pricing_locked (pricing_locked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE period_fee_items (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    fee_period_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    unit VARCHAR(32) NOT NULL DEFAULT 'VND/M2/MONTH',
    unit_price DECIMAL(15,2) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_period_fee_items_period_type UNIQUE (fee_period_id, fee_type_id),
    CONSTRAINT fk_period_fee_items_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_period_fee_items_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_period_fee_items_price CHECK (unit_price > 0),
    CONSTRAINT ck_period_fee_items_unit CHECK (unit = 'VND/M2/MONTH'),
    INDEX ix_period_fee_items_type (fee_type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Append-only configuration and immutable per-period dates. No business defaults or legacy backfill.
CREATE TABLE billing_schedule_versions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    effective_year SMALLINT NOT NULL,
    effective_month TINYINT NOT NULL,
    issue_day TINYINT NOT NULL,
    due_day TINYINT NOT NULL,
    collection_wait_days INT NOT NULL,
    notification_channel VARCHAR(32) NOT NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_billing_schedule_version_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_billing_schedule_effective_year CHECK (effective_year BETWEEN 1 AND 9999),
    CONSTRAINT ck_billing_schedule_effective_month CHECK (effective_month BETWEEN 1 AND 12),
    CONSTRAINT ck_billing_schedule_issue_day CHECK (issue_day BETWEEN 1 AND 31),
    CONSTRAINT ck_billing_schedule_due_day CHECK (due_day BETWEEN issue_day AND 31),
    CONSTRAINT ck_billing_schedule_wait_days CHECK (collection_wait_days >= 0),
    CONSTRAINT ck_billing_schedule_channel CHECK (BINARY notification_channel = BINARY 'IN_APP'),
    INDEX ix_billing_schedule_effective (effective_year, effective_month, id),
    INDEX ix_billing_schedule_creator (created_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE billing_schedule_state (
    id TINYINT NOT NULL PRIMARY KEY,
    latest_version_id BIGINT NULL,
    CONSTRAINT ck_billing_schedule_singleton CHECK (id = 1),
    CONSTRAINT fk_billing_schedule_latest FOREIGN KEY (latest_version_id) REFERENCES billing_schedule_versions(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO billing_schedule_state(id) VALUES (1);

CREATE TABLE fee_period_schedules (
    fee_period_id BIGINT NOT NULL PRIMARY KEY,
    schedule_version_id BIGINT NOT NULL,
    issue_date DATE NOT NULL,
    due_date DATE NOT NULL,
    reminder_from_date DATE NOT NULL,
    collection_from_date DATE NOT NULL,
    finalized_by BIGINT NOT NULL,
    finalized_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_fee_period_schedule_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_fee_period_schedule_version FOREIGN KEY (schedule_version_id) REFERENCES billing_schedule_versions(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_fee_period_schedule_actor FOREIGN KEY (finalized_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_fee_period_schedule_dates CHECK (due_date >= issue_date AND reminder_from_date > due_date AND collection_from_date >= reminder_from_date),
    INDEX ix_fee_period_schedule_issue (issue_date),
    INDEX ix_fee_period_schedule_reminder (reminder_from_date),
    INDEX ix_fee_period_schedule_collection (collection_from_date),
    INDEX ix_fee_period_schedule_version (schedule_version_id),
    INDEX ix_fee_period_schedule_actor (finalized_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Add management dates without rewriting any previously finalized schedule or price.
ALTER TABLE fee_periods
    ADD COLUMN collection_started_at DATETIME(6) NULL,
    ADD COLUMN expected_end_date DATE NULL,
    ADD COLUMN timing_revision BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_fee_period_timing_revision CHECK (timing_revision >= 0),
    ADD CONSTRAINT ck_fee_period_actual_times CHECK (collection_started_at IS NULL OR closed_at IS NULL OR closed_at >= collection_started_at),
    ADD CONSTRAINT ck_fee_period_started_pricing CHECK (collection_started_at IS NULL OR pricing_locked_at IS NOT NULL),
    ADD INDEX ix_fee_period_expected_end (expected_end_date);

CREATE TABLE fee_period_timing_changes (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    fee_period_id BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    previous_end_date DATE NULL,
    new_end_date DATE NOT NULL,
    reason VARCHAR(500) NULL,
    changed_by BIGINT NOT NULL,
    changed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_period_timing_change_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_period_timing_change_actor FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT uk_period_timing_change_revision UNIQUE (fee_period_id, revision),
    CONSTRAINT ck_period_timing_change_revision CHECK (revision > 0),
    INDEX ix_period_timing_change_actor (changed_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- No fabricated start/end or issuance data.
ALTER TABLE fee_periods ADD COLUMN name VARCHAR(150) NULL, ADD COLUMN description VARCHAR(500) NULL;
UPDATE fee_periods SET name=CONCAT('Thu phí chung cư tháng ',LPAD(month,2,'0'),'/',LPAD(year,4,'0')) WHERE name IS NULL;
ALTER TABLE fee_periods MODIFY COLUMN name VARCHAR(150) NOT NULL,
    ADD CONSTRAINT ck_fee_period_name CHECK (CHAR_LENGTH(TRIM(name)) > 0);
-- Explicit removal is distinct from a fee that has not been configured yet.
ALTER TABLE period_fee_items ADD COLUMN applicable BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT ck_period_fee_applicable CHECK (applicable IN (0,1)),
    ADD INDEX ix_period_fee_applicable (fee_period_id,applicable);

-- Retain legacy schedule/settings tables as archives; runtime no longer reads or writes them.
ALTER TABLE fee_periods ADD COLUMN due_date DATE NULL;
UPDATE fee_periods p JOIN fee_period_schedules s ON s.fee_period_id=p.id
    SET p.due_date=s.due_date WHERE p.due_date IS NULL;
-- Old periods without a finalized schedule stay NULL until explicitly configured.
-- Do not invent deadlines, starts, ends, or rewrite inconsistent historical dates.
ALTER TABLE fee_period_timing_changes
    ADD COLUMN previous_due_date DATE NULL,
    ADD COLUMN new_due_date DATE NULL;

-- Phase 8 residence registrations, integrated after billing V22.
ALTER TABLE residence_requests
    MODIFY COLUMN request_type ENUM(
        'UPDATE_RESIDENT',
        'ADD_RESIDENT',
        'REMOVE_RESIDENT',
        'CHANGE_REPRESENTATIVE',
        'PERMANENT_RESIDENCE',
        'TEMPORARY_RESIDENCE',
        'TEMPORARY_ABSENCE',
        'MOVE_OUT_HOUSEHOLD'
    ) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT';

CREATE TABLE residence_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    registration_type ENUM('PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE') NOT NULL,
    status ENUM('ACTIVE','ENDED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    start_date DATE NOT NULL,
    end_date DATE NULL,
    address_or_destination VARCHAR(255) NULL,
    reason VARCHAR(500) NOT NULL,
    registered_by BIGINT NOT NULL,
    ended_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_reg_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_reg_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_reg_registered_by FOREIGN KEY (registered_by) REFERENCES users(id),
    CONSTRAINT fk_reg_ended_by FOREIGN KEY (ended_by) REFERENCES users(id),
    CONSTRAINT ck_reg_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_reg_temp_end_date CHECK (registration_type = 'PERMANENT_RESIDENCE' OR end_date IS NOT NULL),
    INDEX ix_reg_household_type_status (household_id, registration_type, status),
    INDEX ix_reg_resident_type_status_dates (resident_id, registration_type, status, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- P11.01: persistence only. No invoice issuance, tariff calculation or payment data.
-- The composite FK preserves the apartment of the historical household.
ALTER TABLE households ADD CONSTRAINT uk_households_id_apartment UNIQUE (id, apartment_id);

CREATE TABLE invoices (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    invoice_no VARCHAR(40) NOT NULL,
    apartment_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    fee_period_id BIGINT NOT NULL,
    responsible_user_id BIGINT NOT NULL,
    apartment_code_snapshot VARCHAR(32) NOT NULL,
    apartment_area_snapshot DECIMAL(10,2) NOT NULL,
    payer_name_snapshot VARCHAR(120) NOT NULL,
    total_amount DECIMAL(18,0) NOT NULL,
    status ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
    issued_by BIGINT NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_invoices_no UNIQUE (invoice_no),
    CONSTRAINT uk_invoices_apartment_period UNIQUE (apartment_id, fee_period_id),
    CONSTRAINT uk_invoices_id_total UNIQUE (id, total_amount),
    CONSTRAINT fk_invoices_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_invoices_household_apartment FOREIGN KEY (household_id, apartment_id) REFERENCES households(id, apartment_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_invoices_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_invoices_responsible FOREIGN KEY (responsible_user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_invoices_issuer FOREIGN KEY (issued_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_invoices_no CHECK (CHAR_LENGTH(TRIM(invoice_no)) > 0),
    CONSTRAINT ck_invoices_code_snapshot CHECK (CHAR_LENGTH(TRIM(apartment_code_snapshot)) > 0),
    CONSTRAINT ck_invoices_payer_snapshot CHECK (CHAR_LENGTH(TRIM(payer_name_snapshot)) > 0),
    CONSTRAINT ck_invoices_area CHECK (apartment_area_snapshot > 0),
    CONSTRAINT ck_invoices_total CHECK (total_amount > 0),
    CONSTRAINT ck_invoices_status CHECK (status IN ('UNPAID','PAID')),
    INDEX ix_invoices_period_status (fee_period_id, status),
    INDEX ix_invoices_household_period (household_id, fee_period_id),
    INDEX ix_invoices_household_apartment (household_id, apartment_id),
    INDEX ix_invoices_responsible_household (responsible_user_id, household_id, issued_at),
    INDEX ix_invoices_issuer (issued_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE invoice_items (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    fee_name_snapshot VARCHAR(120) NOT NULL,
    unit_snapshot VARCHAR(32) NOT NULL,
    area_snapshot DECIMAL(10,2) NOT NULL,
    unit_price_snapshot DECIMAL(15,2) NOT NULL,
    amount DECIMAL(18,0) NOT NULL,
    CONSTRAINT uk_invoice_items_invoice_type UNIQUE (invoice_id, fee_type_id),
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_invoice_items_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_invoice_items_name CHECK (CHAR_LENGTH(TRIM(fee_name_snapshot)) > 0),
    CONSTRAINT ck_invoice_items_unit CHECK (unit_snapshot = 'VND/M2/MONTH'),
    CONSTRAINT ck_invoice_items_area CHECK (area_snapshot > 0),
    CONSTRAINT ck_invoice_items_price CHECK (unit_price_snapshot > 0),
    CONSTRAINT ck_invoice_items_amount CHECK (amount > 0),
    CONSTRAINT ck_invoice_items_amount_snapshot CHECK (amount = ROUND(area_snapshot * unit_price_snapshot, 0)),
    INDEX ix_invoice_items_type (fee_type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Immutable completion receipt makes start retries return the original batch result.
CREATE TABLE fee_period_payer_choices (
    fee_period_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    option_key VARCHAR(80) NOT NULL,
    household_id BIGINT NULL,
    responsible_user_id BIGINT NULL,
    representative_resident_id BIGINT NULL,
    cutoff_date DATE NOT NULL,
    confirmed_by BIGINT NOT NULL,
    confirmed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (fee_period_id, apartment_id),
    FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id),
    FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    FOREIGN KEY (household_id) REFERENCES households(id),
    FOREIGN KEY (responsible_user_id) REFERENCES users(id),
    FOREIGN KEY (representative_resident_id) REFERENCES residents(id),
    FOREIGN KEY (confirmed_by) REFERENCES users(id)
);

CREATE TABLE fee_period_start_results (
    fee_period_id BIGINT NOT NULL PRIMARY KEY,
    collection_started_at DATETIME(6) NOT NULL,
    invoice_count INT NOT NULL,
    skipped_apartment_count BIGINT NOT NULL,
    total_amount DECIMAL(25,0) NOT NULL,
    CONSTRAINT fk_start_result_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT,
    CONSTRAINT ck_start_result_counts CHECK (invoice_count >= 0 AND skipped_apartment_count >= 0),
    CONSTRAINT ck_start_result_total CHECK (total_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- IN_APP delivery is the committed database record; no email/network side effects.
CREATE TABLE payment_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    recipient_user_id BIGINT NOT NULL,
    channel VARCHAR(16) NOT NULL DEFAULT 'IN_APP',
    period_name VARCHAR(150) NOT NULL,
    invoice_no VARCHAR(40) NOT NULL,
    amount DECIMAL(18,0) NOT NULL,
    due_date DATE NOT NULL,
    message TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_payment_notification_invoice UNIQUE (invoice_id),
    CONSTRAINT fk_payment_notification_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_notification_recipient FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT ck_payment_notification_channel CHECK (channel = 'IN_APP'),
    CONSTRAINT ck_payment_notification_amount CHECK (amount > 0),
    INDEX ix_payment_notification_recipient (recipient_user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Canonical Phase 14 receipt model, extended for atomic settlement and real-transfer identity.
-- V24 is already occupied on this branch; do not import Phase 14's V24__receipts.sql.
CREATE TABLE receipts (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    receipt_code VARCHAR(32) NOT NULL,
    receipt_type ENUM('INVOICE','DONATION') NOT NULL,
    payment_method ENUM('CASH','QR') NOT NULL,
    invoice_id BIGINT NULL,
    donation_campaign_id BIGINT NULL,
    household_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    payer_user_id BIGINT NULL,
    payer_name_snapshot VARCHAR(120) NOT NULL,
    apartment_code_snapshot VARCHAR(32) NOT NULL,
    title_snapshot VARCHAR(200) NOT NULL,
    items_snapshot JSON NOT NULL,
    amount DECIMAL(18,0) NOT NULL,
    confirmed_by BIGINT NULL,
    confirmed_by_name_snapshot VARCHAR(120) NULL,
    payment_channel VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_id VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    source_transaction_id VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NULL,
    paid_at DATETIME(6) NOT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_receipts_code UNIQUE(receipt_code),
    CONSTRAINT uk_receipts_invoice UNIQUE(invoice_id),
    CONSTRAINT uk_receipts_request UNIQUE(request_id),
    CONSTRAINT uk_receipts_source_transaction UNIQUE(payment_channel, source_transaction_id),
    CONSTRAINT fk_receipts_invoice_amount FOREIGN KEY(invoice_id,amount) REFERENCES invoices(id,total_amount) ON DELETE RESTRICT,
    CONSTRAINT fk_receipts_household_apartment FOREIGN KEY(household_id,apartment_id) REFERENCES households(id,apartment_id) ON DELETE RESTRICT,
    CONSTRAINT fk_receipts_payer_user FOREIGN KEY(payer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_receipts_confirmed_by FOREIGN KEY(confirmed_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_receipts_amount CHECK(amount>0),
    CONSTRAINT chk_receipts_identity CHECK(CHAR_LENGTH(TRIM(receipt_code))>0 AND CHAR_LENGTH(TRIM(request_id))>0 AND CHAR_LENGTH(TRIM(payment_channel))>0),
    CONSTRAINT chk_receipts_snapshots CHECK(CHAR_LENGTH(TRIM(payer_name_snapshot))>0 AND CHAR_LENGTH(TRIM(apartment_code_snapshot))>0 AND CHAR_LENGTH(TRIM(title_snapshot))>0 AND JSON_TYPE(items_snapshot)='ARRAY' AND JSON_LENGTH(items_snapshot)>0),
    CONSTRAINT chk_receipts_type CHECK((receipt_type='INVOICE' AND invoice_id IS NOT NULL AND donation_campaign_id IS NULL AND payer_user_id IS NOT NULL) OR (receipt_type='DONATION' AND invoice_id IS NULL AND donation_campaign_id IS NOT NULL AND donation_campaign_id>0)),
    CONSTRAINT chk_receipts_confirmation CHECK((confirmed_by IS NULL AND confirmed_by_name_snapshot IS NULL OR confirmed_by IS NOT NULL AND confirmed_by_name_snapshot IS NOT NULL AND CHAR_LENGTH(TRIM(confirmed_by_name_snapshot))>0) AND ((payment_method='CASH' AND confirmed_by IS NOT NULL AND source_transaction_id IS NULL) OR (payment_method='QR' AND source_transaction_id IS NOT NULL AND CHAR_LENGTH(TRIM(source_transaction_id))>0))),
    INDEX idx_receipts_paid_at(paid_at),
    INDEX idx_receipts_type_paid_at(receipt_type,paid_at),
    INDEX idx_receipts_household_paid_at(household_id,paid_at),
    INDEX idx_receipts_payer_user_paid_at(payer_user_id,paid_at),
    INDEX idx_receipts_campaign_paid_at(donation_campaign_id,paid_at)
);

-- V27: pause/resume collection without reopening configuration.
ALTER TABLE fee_periods ADD COLUMN collection_paused BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE payment_transactions (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 invoice_id BIGINT NOT NULL,
 payment_channel VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 request_id VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 provider_reference VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 expected_amount DECIMAL(18,0) NOT NULL,
 received_amount DECIMAL(18,0) NULL,
 currency CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'VND',
 status ENUM('PENDING','SUCCESS','EXPIRED','MISMATCH','FAILED','DUPLICATE','REVIEW') NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT uk_payment_tx_channel_request UNIQUE(payment_channel,request_id),
 CONSTRAINT uk_payment_tx_reference UNIQUE(payment_channel,provider_reference),
 CONSTRAINT fk_payment_tx_invoice FOREIGN KEY(invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT,
 CONSTRAINT chk_payment_tx_amount CHECK(expected_amount>0 AND (received_amount IS NULL OR received_amount>=0)),
 INDEX idx_payment_tx_invoice_status(invoice_id,status),
 INDEX idx_payment_tx_expiry(status,expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payment_events (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 payment_transaction_id BIGINT NULL,
 payment_channel VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 provider_reference VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NULL,
 source_transaction_id VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NULL,
 event_id VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 amount DECIMAL(18,0) NULL,
 currency CHAR(3) CHARACTER SET ascii COLLATE ascii_bin NULL,
 provider_status VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
 signature_valid BOOLEAN NOT NULL,
 disposition ENUM('PENDING','SETTLED','EXPIRED','FAILED','MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW') NOT NULL,
 payload JSON NOT NULL,
 received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT uk_payment_event_provider_event UNIQUE(payment_channel,event_id),
 CONSTRAINT fk_payment_event_transaction FOREIGN KEY(payment_transaction_id) REFERENCES payment_transactions(id) ON DELETE RESTRICT,
 CONSTRAINT chk_payment_event_amount CHECK(amount IS NULL OR amount>=0),
 INDEX idx_payment_event_disposition_time(disposition,received_at),
 INDEX idx_payment_event_source(payment_channel,source_transaction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- Phase 13 integrated after the invoice/QR V28 schema.
CREATE TABLE donation_campaigns (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    purpose VARCHAR(500) NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    status ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN',
    revision BIGINT NOT NULL DEFAULT 0,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_donation_campaign_code UNIQUE (code),
    CONSTRAINT fk_donation_campaign_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_donation_campaign_code CHECK (CHAR_LENGTH(TRIM(code)) > 0),
    CONSTRAINT ck_donation_campaign_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT ck_donation_campaign_purpose CHECK (CHAR_LENGTH(TRIM(purpose)) > 0),
    CONSTRAINT ck_donation_campaign_dates CHECK (ends_on >= starts_on),
    CONSTRAINT ck_donation_campaign_revision CHECK (revision >= 0),
    INDEX ix_donation_campaign_status_dates (status, starts_on, ends_on)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE receipts
    ADD CONSTRAINT fk_receipts_donation_campaign FOREIGN KEY (donation_campaign_id)
        REFERENCES donation_campaigns(id) ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE TABLE notification_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT NULL,
    sent_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_notification_logs_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE RESTRICT,
    INDEX ix_notification_logs_sent (sent_at),
    INDEX ix_notification_logs_invoice (invoice_id)
);

CREATE TABLE vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    household_id BIGINT NOT NULL,
    license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    vehicle_type VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_vehicle_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_vehicle_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$'),
    CONSTRAINT ck_vehicle_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR')),
    UNIQUE KEY uq_vehicle_identity (id, license_plate),
    INDEX ix_vehicle_household (household_id)
);

CREATE TABLE parking_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    active_license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN license_plate ELSE NULL END) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_parking_vehicle FOREIGN KEY (vehicle_id, license_plate) REFERENCES vehicles(id, license_plate) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_parking_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_parking_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_parking_lifecycle CHECK ((status = 'ACTIVE' AND end_date IS NULL) OR (status = 'INACTIVE' AND end_date IS NOT NULL)),
    UNIQUE KEY uq_parking_active_plate (active_license_plate),
    INDEX ix_parking_vehicle_history (vehicle_id, start_date, id),
    INDEX ix_parking_status_start (status, start_date)
);

ALTER TABLE parking_registrations
    ADD COLUMN household_id BIGINT NULL,
    ADD COLUMN vehicle_type VARCHAR(20) NULL;
UPDATE parking_registrations p JOIN vehicles v ON v.id = p.vehicle_id
SET p.household_id = v.household_id, p.vehicle_type = v.vehicle_type;
ALTER TABLE parking_registrations
    MODIFY household_id BIGINT NOT NULL,
    MODIFY vehicle_type VARCHAR(20) NOT NULL,
    DROP FOREIGN KEY fk_parking_vehicle,
    ADD CONSTRAINT fk_parking_vehicle_identity FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_parking_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT ck_parking_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR')),
    ADD CONSTRAINT ck_parking_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$'),
    ADD INDEX ix_parking_household (household_id, start_date);

ALTER TABLE residence_requests
    MODIFY request_type ENUM('UPDATE_RESIDENT','ADD_RESIDENT','REMOVE_RESIDENT','CHANGE_REPRESENTATIVE',
        'PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE','MOVE_OUT_HOUSEHOLD',
        'REGISTER_VEHICLE','STOP_VEHICLE') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT',
    ADD COLUMN vehicle_id BIGINT NULL,
    ADD COLUMN parking_registration_id BIGINT NULL,
    ADD CONSTRAINT fk_request_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_request_parking FOREIGN KEY (parking_registration_id) REFERENCES parking_registrations(id) ON DELETE RESTRICT,
    ADD INDEX ix_requests_type_status (request_type, status, id);

CREATE TABLE request_result_notifications (
    request_id BIGINT NOT NULL PRIMARY KEY,
    recipient_user_id BIGINT NOT NULL,
    message VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_request_result_request FOREIGN KEY (request_id) REFERENCES residence_requests(id) ON DELETE RESTRICT,
    CONSTRAINT fk_request_result_user FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX ix_request_result_recipient (recipient_user_id, created_at, request_id)
);

ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code,
    DROP CHECK ck_fee_types_method,
    MODIFY calculation_method ENUM('BY_AREA','BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN default_unit_price DECIMAL(15,2) NULL,
    ADD CONSTRAINT ck_fee_types_code_v36 CHECK (code IN ('SERVICE','MANAGEMENT','PARKING_MOTORBIKE','PARKING_CAR')),
    ADD CONSTRAINT ck_fee_types_method_v36 CHECK (
        (code IN ('SERVICE','MANAGEMENT') AND calculation_method='BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE','PARKING_CAR') AND calculation_method='BY_VEHICLE')),
    ADD CONSTRAINT ck_fee_types_default_price CHECK (default_unit_price IS NULL OR default_unit_price>0);

INSERT INTO fee_types(code,name,description,calculation_method,default_unit_price) VALUES
('PARKING_MOTORBIKE','Phí gửi xe máy','Bao gồm xe máy điện. Gửi ít nhất một ngày trong tháng tính đủ tháng.','BY_VEHICLE',70000.00),
('PARKING_CAR','Phí gửi ô tô','Gửi ít nhất một ngày trong tháng tính đủ tháng.','BY_VEHICLE',1200000.00);

ALTER TABLE period_fee_items
    DROP CHECK ck_period_fee_items_unit,
    ADD CONSTRAINT ck_period_fee_items_unit_v36 CHECK (unit IN ('VND/M2/MONTH','VND/VEHICLE/MONTH'));

ALTER TABLE invoice_items
    ADD COLUMN calculation_method_snapshot ENUM('BY_AREA','BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN quantity_snapshot DECIMAL(10,2) NULL;
UPDATE invoice_items SET quantity_snapshot=area_snapshot;
ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_unit,
    DROP CHECK ck_invoice_items_amount_snapshot,
    ADD CONSTRAINT ck_invoice_items_unit_v36 CHECK (
        (calculation_method_snapshot='BY_AREA' AND unit_snapshot='VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot=area_snapshot)) OR
        (calculation_method_snapshot='BY_VEHICLE' AND unit_snapshot='VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot>0 AND quantity_snapshot=FLOOR(quantity_snapshot))),
    ADD CONSTRAINT ck_invoice_items_quantity CHECK (quantity_snapshot IS NULL OR quantity_snapshot>0),
    ADD CONSTRAINT ck_invoice_items_amount_v36 CHECK (amount=ROUND(COALESCE(quantity_snapshot,area_snapshot)*unit_price_snapshot,0));

CREATE INDEX ix_parking_monthly ON parking_registrations(household_id,vehicle_type,start_date,end_date,license_plate);

-- Existing periods keep their original payer and issuance rules.
ALTER TABLE fee_periods ADD COLUMN billing_version INT NOT NULL DEFAULT 1;
ALTER TABLE fee_periods ADD CONSTRAINT ck_fee_period_billing_version CHECK (billing_version IN (1,2));
-- A separate invoice per household prevents transferring an old household's parking debt.
ALTER TABLE invoices ADD CONSTRAINT uk_invoices_household_period UNIQUE (household_id,fee_period_id);
CREATE INDEX ix_invoices_apartment_period ON invoices(apartment_id,fee_period_id);
ALTER TABLE invoices DROP INDEX uk_invoices_apartment_period;
ALTER TABLE invoice_items ADD COLUMN vehicles_snapshot JSON NULL;

CREATE TABLE utility_tariffs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    utility_type VARCHAR(20) NOT NULL,
    tier_order INT NOT NULL,
    from_value DECIMAL(12,2) NOT NULL,
    to_value DECIMAL(12,2) NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    vat_rate DECIMAL(5,2) NOT NULL DEFAULT 8.00,
    env_fee_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_utility_tariffs_type CHECK (utility_type IN ('ELECTRICITY', 'WATER')),
    CONSTRAINT ck_utility_tariffs_tier CHECK (tier_order >= 1),
    CONSTRAINT ck_utility_tariffs_from CHECK (from_value >= 0),
    CONSTRAINT ck_utility_tariffs_range CHECK (to_value IS NULL OR to_value > from_value),
    CONSTRAINT ck_utility_tariffs_price CHECK (unit_price > 0),
    CONSTRAINT ck_utility_tariffs_vat CHECK (vat_rate >= 0),
    CONSTRAINT ck_utility_tariffs_env CHECK (env_fee_rate >= 0),
    CONSTRAINT ck_utility_tariffs_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    INDEX ix_utility_tariffs_lookup (utility_type, is_active, effective_from, tier_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE utility_meter_readings (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    fee_period_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    utility_type VARCHAR(20) NOT NULL,
    previous_reading DECIMAL(12,2) NOT NULL,
    current_reading DECIMAL(12,2) NOT NULL,
    consumption DECIMAL(12,2) NOT NULL,
    is_meter_reset BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(255) NULL,
    recorded_by BIGINT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_utility_reading_period_apt_type UNIQUE (fee_period_id, apartment_id, utility_type),
    CONSTRAINT fk_utility_readings_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_user FOREIGN KEY (recorded_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_utility_readings_type CHECK (utility_type IN ('ELECTRICITY', 'WATER')),
    CONSTRAINT ck_utility_readings_prev CHECK (previous_reading >= 0),
    CONSTRAINT ck_utility_readings_curr CHECK (current_reading >= 0),
    CONSTRAINT ck_utility_readings_cons CHECK (consumption >= 0),
    CONSTRAINT ck_utility_readings_meter CHECK (
        (is_meter_reset = TRUE AND consumption = current_reading) OR
        (is_meter_reset = FALSE AND current_reading >= previous_reading AND consumption = current_reading - previous_reading)
    ),
    INDEX ix_utility_readings_household (household_id, fee_period_id),
    INDEX ix_utility_readings_apt_type (apartment_id, utility_type, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code_v36,
    DROP CHECK ck_fee_types_method_v36,
    MODIFY calculation_method ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_fee_types_code_v38 CHECK (code IN ('SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR', 'ELECTRICITY', 'WATER')),
    ADD CONSTRAINT ck_fee_types_method_v38 CHECK (
        (code IN ('SERVICE', 'MANAGEMENT') AND calculation_method = 'BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE', 'PARKING_CAR') AND calculation_method = 'BY_VEHICLE') OR
        (code IN ('ELECTRICITY', 'WATER') AND calculation_method = 'BY_METER')
    );

INSERT INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('ELECTRICITY', 'Tiền điện sinh hoạt', 'Tính theo chỉ số công tơ điện bậc thang (kWh) và thuế VAT.', 'BY_METER', NULL),
    ('WATER', 'Tiền nước sạch sinh hoạt', 'Tính theo chỉ số đồng hồ nước bậc thang (m3), phí BVMT và thuế VAT.', 'BY_METER', NULL);

ALTER TABLE invoices
    DROP CHECK ck_invoices_total,
    ADD CONSTRAINT ck_invoices_total_v38 CHECK (total_amount >= 0);

ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_price,
    DROP CHECK ck_invoice_items_amount,
    DROP CHECK ck_invoice_items_unit_v36,
    DROP CHECK ck_invoice_items_quantity,
    DROP CHECK ck_invoice_items_amount_v36,
    MODIFY calculation_method_snapshot ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN tier_breakdown_json TEXT NULL,
    ADD CONSTRAINT ck_invoice_items_price_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND unit_price_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND unit_price_snapshot > 0)
    ),
    ADD CONSTRAINT ck_invoice_items_quantity_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND quantity_snapshot IS NOT NULL AND quantity_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND (quantity_snapshot IS NULL OR quantity_snapshot > 0))
    ),
    ADD CONSTRAINT ck_invoice_items_unit_v38 CHECK (
        (calculation_method_snapshot = 'BY_AREA' AND unit_snapshot = 'VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot = area_snapshot)) OR
        (calculation_method_snapshot = 'BY_VEHICLE' AND unit_snapshot = 'VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot > 0 AND quantity_snapshot = FLOOR(quantity_snapshot)) OR
        (calculation_method_snapshot = 'BY_METER' AND unit_snapshot IN ('VND/kWh', 'VND/m3'))
    ),
    ADD CONSTRAINT ck_invoice_items_amount_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND amount >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND amount > 0 AND amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0))
    );

INSERT INTO utility_tariffs (utility_type, tier_order, from_value, to_value, unit_price, vat_rate, env_fee_rate, effective_from, effective_to, is_active) VALUES
    ('ELECTRICITY', 1,   0.00,  50.00, 1893.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 2,  50.00, 100.00, 1956.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 3, 100.00, 200.00, 2271.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 4, 200.00, 300.00, 2860.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 5, 300.00, 400.00, 3197.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 6, 400.00,   NULL, 3302.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('WATER',       1,   0.00,  10.00, 8500.00, 5.00,10.00, '2025-01-01', NULL, TRUE),
    ('WATER',       2,  10.00,  20.00, 9900.00, 5.00,10.00, '2025-01-01', NULL, TRUE),
    ('WATER',       3,  20.00,  30.00,16000.00, 5.00,10.00, '2025-01-01', NULL, TRUE),
    ('WATER',       4,  30.00,   NULL,27000.00, 5.00,10.00, '2025-01-01', NULL, TRUE);

ALTER TABLE fee_periods
    ADD COLUMN period_type ENUM('MONTHLY_GENERAL', 'UTILITY', 'SPECIAL') NOT NULL DEFAULT 'MONTHLY_GENERAL',
    ADD COLUMN monthly_general_key VARCHAR(16) GENERATED ALWAYS AS (
        CASE WHEN period_type = 'MONTHLY_GENERAL' THEN CONCAT(year, '-', month) ELSE NULL END
    ) STORED,
    DROP INDEX uk_fee_periods_year_month,
    ADD CONSTRAINT uk_fee_periods_monthly_general UNIQUE (monthly_general_key),
    ADD INDEX ix_fee_periods_type_month (period_type, year, month);

ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code_v38,
    DROP CHECK ck_fee_types_method_v38,
    MODIFY calculation_method ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER', 'BY_HOUSEHOLD') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_fee_types_code_v39 CHECK (
        code IN ('SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR', 'ELECTRICITY', 'WATER', 'INTERNET', 'MAINTENANCE', 'EXTRA_FEE')
    ),
    ADD CONSTRAINT ck_fee_types_method_v39 CHECK (
        (code IN ('SERVICE', 'MANAGEMENT') AND calculation_method = 'BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE', 'PARKING_CAR') AND calculation_method = 'BY_VEHICLE') OR
        (code IN ('ELECTRICITY', 'WATER') AND calculation_method = 'BY_METER') OR
        (code IN ('INTERNET', 'MAINTENANCE', 'EXTRA_FEE') AND calculation_method IN ('BY_HOUSEHOLD', 'BY_AREA'))
    );

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('INTERNET', 'Phí Internet / Wifi', 'Khoản thu Internet/Wifi cố định theo từng hộ gia đình (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL),
    ('MAINTENANCE', 'Phí bảo trì chung cư', 'Khoản thu bảo trì, sửa chữa định kỳ hoặc theo đợt riêng (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL);

ALTER TABLE period_fee_items
    DROP CHECK ck_period_fee_items_unit_v36,
    ADD CONSTRAINT ck_period_fee_items_unit_v39 CHECK (unit IN ('VND/M2/MONTH', 'VND/VEHICLE/MONTH', 'VND/HOUSEHOLD'));

ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_price_v38,
    DROP CHECK ck_invoice_items_amount_v38,
    DROP CHECK ck_invoice_items_unit_v38,
    DROP CHECK ck_invoice_items_quantity_v38,
    MODIFY calculation_method_snapshot ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER', 'BY_HOUSEHOLD') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_invoice_items_price_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND unit_price_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND unit_price_snapshot > 0)
    ),
    ADD CONSTRAINT ck_invoice_items_quantity_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND quantity_snapshot IS NOT NULL AND quantity_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND (quantity_snapshot IS NULL OR quantity_snapshot > 0))
    ),
    ADD CONSTRAINT ck_invoice_items_unit_v39 CHECK (
        (calculation_method_snapshot = 'BY_AREA' AND unit_snapshot = 'VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot = area_snapshot)) OR
        (calculation_method_snapshot = 'BY_VEHICLE' AND unit_snapshot = 'VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot > 0 AND quantity_snapshot = FLOOR(quantity_snapshot)) OR
        (calculation_method_snapshot = 'BY_HOUSEHOLD' AND unit_snapshot = 'VND/HOUSEHOLD'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot = 1.00) OR
        (calculation_method_snapshot = 'BY_METER' AND unit_snapshot IN ('VND/kWh', 'VND/m3'))
    ),
    ADD CONSTRAINT ck_invoice_items_amount_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND amount >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND amount > 0 AND amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0))
    );


ALTER TABLE period_fee_items MODIFY COLUMN unit_price DECIMAL(15,2) NULL;

-- V41: Cho phép đặt tên khoản thu riêng trên từng đợt thu đột xuất (custom_name) và seed sẵn mã EXTRA_FEE

ALTER TABLE period_fee_items
    ADD COLUMN custom_name VARCHAR(120) NULL;

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('EXTRA_FEE', 'Khoản thu đột xuất', 'Khoản thu phát sinh đột xuất theo từng đợt riêng (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL);

-- Retain historical references while removing Internet/Wifi from new collections.
UPDATE fee_types SET active = FALSE WHERE code = 'INTERNET';

ALTER TABLE period_fee_items MODIFY COLUMN custom_name VARCHAR(150) NULL;

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price)
VALUES ('EXTRA_FEE', 'Phí khác', 'Khoản thu có tên riêng theo từng đợt thu.', 'BY_HOUSEHOLD', NULL);

UPDATE fee_types SET name = 'Phí khác' WHERE code = 'EXTRA_FEE';
