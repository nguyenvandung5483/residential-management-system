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
