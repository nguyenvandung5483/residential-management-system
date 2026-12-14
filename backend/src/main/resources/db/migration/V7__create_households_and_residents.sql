CREATE TABLE household_code_sequence (
    id INT PRIMARY KEY,
    next_value BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO household_code_sequence (id, next_value) VALUES (1, 1);

CREATE TABLE households (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(32) NOT NULL,
    apartment_id BIGINT NULL,
    representative_resident_id BIGINT NULL,
    status ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    move_in_date DATE NULL,
    note VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_households_code UNIQUE (code),
    CONSTRAINT uk_households_apartment UNIQUE (apartment_id),
    CONSTRAINT uk_households_representative UNIQUE (representative_resident_id),
    CONSTRAINT fk_households_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    INDEX ix_households_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE residents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    household_id BIGINT NULL,
    full_name VARCHAR(120) NOT NULL,
    date_of_birth DATE NULL,
    gender ENUM('MALE', 'FEMALE', 'OTHER') NULL,
    relationship VARCHAR(60) NOT NULL,
    phone VARCHAR(20) NULL,
    national_id VARCHAR(20) NULL,
    email VARCHAR(254) NULL,
    status ENUM('RESIDING', 'TEMPORARY_RESIDENT', 'TEMPORARY_ABSENT', 'MOVED_OUT') NOT NULL DEFAULT 'RESIDING',
    note VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_residents_national_id UNIQUE (national_id),
    CONSTRAINT uk_residents_id_household UNIQUE (id, household_id),
    CONSTRAINT fk_residents_household FOREIGN KEY (household_id) REFERENCES households(id),
    INDEX ix_residents_household (household_id),
    INDEX ix_residents_full_name (full_name),
    INDEX ix_residents_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE households
    ADD CONSTRAINT fk_households_representative FOREIGN KEY (representative_resident_id) REFERENCES residents(id),
    ADD CONSTRAINT fk_households_representative_member FOREIGN KEY (representative_resident_id, id) REFERENCES residents(id, household_id);
