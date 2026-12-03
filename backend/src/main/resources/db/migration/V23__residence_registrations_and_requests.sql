ALTER TABLE residence_requests
    MODIFY COLUMN request_type ENUM(
        'UPDATE_RESIDENT',
        'ADD_RESIDENT',
        'REMOVE_RESIDENT',
        'CHANGE_REPRESENTATIVE',
        'PERMANENT_RESIDENCE',
        'TEMPORARY_RESIDENCE',
        'TEMPORARY_ABSENCE',
        'MOVE_OUT_HOUSEHOLD'
    ) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT';

CREATE TABLE residence_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    registration_type ENUM('PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE') NOT NULL,
    status ENUM('ACTIVE','ENDED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    start_date DATE NOT NULL,
    end_date DATE NULL,
    address_or_destination VARCHAR(255) NULL,
    reason VARCHAR(500) NOT NULL,
    registered_by BIGINT NOT NULL,
    ended_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_reg_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_reg_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_reg_registered_by FOREIGN KEY (registered_by) REFERENCES users(id),
    CONSTRAINT fk_reg_ended_by FOREIGN KEY (ended_by) REFERENCES users(id),
    CONSTRAINT ck_reg_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_reg_temp_end_date CHECK (registration_type = 'PERMANENT_RESIDENCE' OR end_date IS NOT NULL),
    INDEX ix_reg_household_type_status (household_id, registration_type, status),
    INDEX ix_reg_resident_type_status_dates (resident_id, registration_type, status, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
