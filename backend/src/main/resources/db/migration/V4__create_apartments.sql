CREATE TABLE apartments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(32) NOT NULL,
    floor INT NOT NULL,
    area DECIMAL(8,2) NOT NULL,
    status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    payer_name VARCHAR(120) NULL,
    payer_phone VARCHAR(20) NULL,
    payer_address VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_apartments_code UNIQUE (code),
    CONSTRAINT ck_apartments_floor CHECK (floor BETWEEN 1 AND 100),
    CONSTRAINT ck_apartments_area CHECK (area > 0 AND area <= 100000),
    INDEX ix_apartments_floor (floor)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
