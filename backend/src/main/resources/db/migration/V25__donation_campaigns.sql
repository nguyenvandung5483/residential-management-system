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
