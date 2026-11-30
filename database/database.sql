-- BlueMoon / MySQL 8.4
-- Schema nghiệp vụ duy nhất. Chọn database bluemoon hoặc bluemoon_test trước khi chạy.
-- Không xóa dữ liệu cũ; các nghiệp vụ đã phát sinh dùng trạng thái thay vì DELETE.

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL, full_name VARCHAR(120) NOT NULL,
    role ENUM('ADMIN','STAFF','OWNER','RESIDENT') NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE, auth_version BIGINT NOT NULL DEFAULT 0,
    email VARCHAR(254), phone VARCHAR(20), created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL, CONSTRAINT uk_users_username UNIQUE (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS account_management_lock (
    id TINYINT PRIMARY KEY, CONSTRAINT ck_account_management_singleton CHECK (id = 1)
) ENGINE=InnoDB;
INSERT IGNORE INTO account_management_lock (id) VALUES (1);

CREATE TABLE IF NOT EXISTS apartments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL, floor INT NOT NULL,
    area DECIMAL(10,2) NOT NULL, status ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    payer_name VARCHAR(120), payer_phone VARCHAR(20), payer_address VARCHAR(255), owner_user_id BIGINT,
    created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_apartments_code UNIQUE (code), CONSTRAINT ck_apartments_floor CHECK (floor BETWEEN 1 AND 100),
    CONSTRAINT ck_apartments_area CHECK (area > 0 AND area <= 100000),
    CONSTRAINT fk_apartment_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    INDEX ix_apartments_floor (floor), INDEX ix_apartment_owner (owner_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS apartment_code_sequence (
    id INT PRIMARY KEY, next_value BIGINT NOT NULL
) ENGINE=InnoDB;
INSERT IGNORE INTO apartment_code_sequence (id, next_value)
SELECT 1, COALESCE(MAX(CAST(SUBSTRING(code, 4) AS UNSIGNED)), 0) + 1
FROM apartments WHERE code REGEXP '^CH-[0-9]+$';

CREATE TABLE IF NOT EXISTS households (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) GENERATED ALWAYS AS (CONCAT('HG-', LPAD(id, 6, '0'))) STORED, name VARCHAR(120) NOT NULL,
    apartment_id BIGINT, owner_user_id BIGINT, representative_id BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    active_apartment_id BIGINT GENERATED ALWAYS AS (CASE WHEN active THEN apartment_id ELSE NULL END) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_households_code UNIQUE (code), CONSTRAINT uk_household_active_apartment UNIQUE (active_apartment_id),
    CONSTRAINT fk_household_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_household_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    INDEX ix_households_apartment (apartment_id), INDEX ix_households_active (active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS residents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, household_id BIGINT, full_name VARCHAR(120) NOT NULL,
    birth_date DATE NOT NULL, gender ENUM('MALE','FEMALE','OTHER') NOT NULL,
    relationship VARCHAR(60) NOT NULL, phone VARCHAR(20), identity_number VARCHAR(32),
    active BOOLEAN NOT NULL DEFAULT TRUE, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_resident_household FOREIGN KEY (household_id) REFERENCES households(id),
    INDEX ix_residents_household (household_id, active), INDEX ix_residents_identity (identity_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @fk_representative_sql = IF(
    (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
     WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'households'
       AND CONSTRAINT_NAME = 'fk_household_representative') = 0,
    'ALTER TABLE households ADD CONSTRAINT fk_household_representative FOREIGN KEY (representative_id) REFERENCES residents(id)',
    'SELECT 1'
);
PREPARE fk_representative_statement FROM @fk_representative_sql;
EXECUTE fk_representative_statement;
DEALLOCATE PREPARE fk_representative_statement;

CREATE TABLE IF NOT EXISTS temporary_registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, resident_id BIGINT NOT NULL, household_id BIGINT, apartment_id BIGINT,
    registration_type ENUM('TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE') NOT NULL,
    start_date DATE NOT NULL, end_date DATE, address VARCHAR(255), reason VARCHAR(500),
    status ENUM('ACTIVE','ENDED','CANCELLED') NOT NULL DEFAULT 'ACTIVE', created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT ck_registration_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT fk_registration_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_registration_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_registration_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_registration_creator FOREIGN KEY (created_by) REFERENCES users(id),
    INDEX ix_registration_resident (resident_id, registration_type, start_date),
    INDEX ix_registration_period (start_date, end_date, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS residence_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, resident_id BIGINT, household_id BIGINT, apartment_id BIGINT,
    event_type ENUM('MOVE_IN','MOVE_OUT','TRANSFER_HOUSEHOLD','TRANSFER_APARTMENT','UPDATE') NOT NULL,
    effective_date DATE NOT NULL, reason VARCHAR(500), before_snapshot JSON, after_snapshot JSON,
    recorded_by BIGINT NOT NULL, recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_residence_event_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_residence_event_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_residence_event_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_residence_event_user FOREIGN KEY (recorded_by) REFERENCES users(id),
    INDEX ix_residence_events_resident (resident_id, effective_date),
    INDEX ix_residence_events_household (household_id, effective_date),
    INDEX ix_residence_events_type (event_type, effective_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fee_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL, name VARCHAR(120) NOT NULL,
    description VARCHAR(500), calculation_method ENUM('BY_AREA') NOT NULL DEFAULT 'BY_AREA', active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_fee_types_code UNIQUE (code), CONSTRAINT uk_fee_types_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fee_periods (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, year SMALLINT NOT NULL, month TINYINT NOT NULL, name VARCHAR(120) NOT NULL,
    status ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN', pricing_locked_at DATETIME(6), closed_at DATETIME(6),
    created_by BIGINT NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_fee_period_year_month UNIQUE (year, month), CONSTRAINT ck_fee_period_month CHECK (month BETWEEN 1 AND 12),
    CONSTRAINT fk_fee_period_creator FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS period_fee_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, fee_period_id BIGINT NOT NULL, fee_type_id BIGINT NOT NULL,
    unit VARCHAR(32) NOT NULL DEFAULT 'VND/M2/MONTH', unit_price DECIMAL(15,2) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_period_fee_type UNIQUE (fee_period_id, fee_type_id), CONSTRAINT ck_period_fee_price CHECK (unit_price > 0),
    CONSTRAINT fk_period_fee_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id),
    CONSTRAINT fk_period_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS invoices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_no VARCHAR(40) NOT NULL, apartment_id BIGINT NOT NULL,
    household_id BIGINT, fee_period_id BIGINT NOT NULL, apartment_code_snapshot VARCHAR(32) NOT NULL,
    apartment_area_snapshot DECIMAL(10,2) NOT NULL, payer_name_snapshot VARCHAR(120) NOT NULL,
    payer_phone_snapshot VARCHAR(20), payer_address_snapshot VARCHAR(255), household_name_snapshot VARCHAR(120),
    total_amount DECIMAL(18,0) NOT NULL, status ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
    issued_by BIGINT NOT NULL, issued_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_invoice_no UNIQUE (invoice_no), CONSTRAINT uk_invoice_apartment_period UNIQUE (apartment_id, fee_period_id),
    CONSTRAINT ck_invoice_amount CHECK (total_amount > 0), CONSTRAINT fk_invoice_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_invoice_household FOREIGN KEY (household_id) REFERENCES households(id), CONSTRAINT fk_invoice_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id),
    CONSTRAINT fk_invoice_issuer FOREIGN KEY (issued_by) REFERENCES users(id), INDEX ix_invoices_period_status (fee_period_id, status), INDEX ix_invoices_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS invoice_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_id BIGINT NOT NULL, fee_type_id BIGINT NOT NULL,
    fee_name_snapshot VARCHAR(120) NOT NULL, unit_snapshot VARCHAR(32) NOT NULL, area_snapshot DECIMAL(10,2) NOT NULL,
    unit_price_snapshot DECIMAL(15,2) NOT NULL, amount DECIMAL(18,0) NOT NULL,
    CONSTRAINT uk_invoice_fee_type UNIQUE (invoice_id, fee_type_id),
    CONSTRAINT ck_invoice_item_values CHECK (area_snapshot > 0 AND unit_price_snapshot > 0 AND amount > 0),
    CONSTRAINT fk_invoice_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id), CONSTRAINT fk_invoice_item_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS contribution_campaigns (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(40) NOT NULL, name VARCHAR(160) NOT NULL, purpose VARCHAR(500),
    start_date DATE NOT NULL, end_date DATE, status ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN', created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), CONSTRAINT uk_campaign_code UNIQUE (code),
    CONSTRAINT ck_campaign_dates CHECK (end_date IS NULL OR end_date >= start_date), CONSTRAINT fk_campaign_creator FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS receipts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, receipt_no VARCHAR(40) NOT NULL, receipt_type ENUM('INVOICE','DONATION') NOT NULL,
    invoice_id BIGINT, campaign_id BIGINT, household_id BIGINT, amount DECIMAL(18,0) NOT NULL,
    payment_method ENUM('CASH','BANK_TRANSFER') NOT NULL, payer_name VARCHAR(120) NOT NULL, payer_phone VARCHAR(20), note VARCHAR(500),
    collected_by BIGINT NOT NULL, paid_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), request_id VARCHAR(100),
    CONSTRAINT uk_receipt_no UNIQUE (receipt_no), CONSTRAINT uk_receipt_invoice UNIQUE (invoice_id), CONSTRAINT uk_receipt_request UNIQUE (request_id),
    CONSTRAINT ck_receipt_amount CHECK (amount > 0),
    CONSTRAINT ck_receipt_source CHECK ((receipt_type='INVOICE' AND invoice_id IS NOT NULL AND campaign_id IS NULL) OR (receipt_type='DONATION' AND invoice_id IS NULL AND campaign_id IS NOT NULL AND household_id IS NOT NULL AND request_id IS NOT NULL)),
    CONSTRAINT fk_receipt_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id), CONSTRAINT fk_receipt_campaign FOREIGN KEY (campaign_id) REFERENCES contribution_campaigns(id),
    CONSTRAINT fk_receipt_household FOREIGN KEY (household_id) REFERENCES households(id), CONSTRAINT fk_receipt_collector FOREIGN KEY (collected_by) REFERENCES users(id),
    INDEX ix_receipts_paid_at (paid_at), INDEX ix_receipts_campaign (campaign_id, paid_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
