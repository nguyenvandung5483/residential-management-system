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
