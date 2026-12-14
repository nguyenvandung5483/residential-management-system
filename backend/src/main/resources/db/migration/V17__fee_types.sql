-- Additive only: existing residence/account data is untouched. No fixed prices or seeds.
CREATE TABLE fee_types (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    calculation_method ENUM('BY_AREA') NOT NULL DEFAULT 'BY_AREA',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_fee_types_code UNIQUE (code),
    CONSTRAINT uk_fee_types_name UNIQUE (name),
    CONSTRAINT ck_fee_types_code CHECK (code IN ('SERVICE', 'MANAGEMENT')),
    CONSTRAINT ck_fee_types_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT ck_fee_types_method CHECK (calculation_method = 'BY_AREA'),
    CONSTRAINT ck_fee_types_active CHECK (active IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
