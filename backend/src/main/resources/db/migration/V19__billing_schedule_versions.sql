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
