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
