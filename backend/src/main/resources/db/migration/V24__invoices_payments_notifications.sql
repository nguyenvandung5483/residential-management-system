-- Phase 11: Invoices, Bank QR Payments, and Email Notification Logs

CREATE TABLE invoices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fee_period_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    payment_code VARCHAR(64) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL,
    paid_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    due_date DATE NOT NULL,
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_invoices PRIMARY KEY (id),
    CONSTRAINT uq_invoices_payment_code UNIQUE (payment_code),
    CONSTRAINT uq_invoices_period_household UNIQUE (fee_period_id, household_id),
    CONSTRAINT fk_invoices_fee_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods (id),
    CONSTRAINT fk_invoices_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT fk_invoices_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    CONSTRAINT chk_invoices_status CHECK (status IN ('UNPAID', 'PAID', 'OVERDUE')),
    CONSTRAINT chk_invoices_total_non_negative CHECK (total_amount >= 0),
    CONSTRAINT chk_invoices_paid_non_negative CHECK (paid_amount >= 0)
);

CREATE INDEX idx_invoices_household_status ON invoices (household_id, status);
CREATE INDEX idx_invoices_period_status ON invoices (fee_period_id, status);

CREATE TABLE invoice_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    fee_name VARCHAR(150) NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    unit_price DECIMAL(15, 2) NOT NULL,
    quantity DECIMAL(15, 2) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    CONSTRAINT pk_invoice_items PRIMARY KEY (id),
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id) ON DELETE CASCADE,
    CONSTRAINT fk_invoice_items_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types (id)
);

CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_id BIGINT NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    method VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    transaction_ref VARCHAR(120) NULL,
    raw_payload TEXT NULL,
    paid_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_payments PRIMARY KEY (id),
    CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT chk_payments_method CHECK (method IN ('BANK_QR', 'CASH')),
    CONSTRAINT chk_payments_status CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    CONSTRAINT chk_payments_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_payments_invoice_id ON payments (invoice_id);
CREATE INDEX idx_payments_transaction_ref ON payments (transaction_ref);

CREATE TABLE notification_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_id BIGINT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT NULL,
    sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notification_logs PRIMARY KEY (id),
    CONSTRAINT fk_notification_logs_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id) ON DELETE SET NULL,
    CONSTRAINT chk_notification_logs_type CHECK (notification_type IN ('INVOICE_ISSUED', 'PAYMENT_REMINDER', 'PAYMENT_SUCCESS')),
    CONSTRAINT chk_notification_logs_status CHECK (status IN ('SENT', 'FAILED', 'SKIPPED'))
);

CREATE INDEX idx_notification_logs_invoice_id ON notification_logs (invoice_id);
