-- Immutable completion receipt makes start retries return the original batch result.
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
