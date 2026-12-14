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
