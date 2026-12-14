CREATE TABLE vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    household_id BIGINT NOT NULL,
    license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    vehicle_type VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_vehicle_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_vehicle_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$'),
    CONSTRAINT ck_vehicle_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR')),
    UNIQUE KEY uq_vehicle_identity (id, license_plate),
    INDEX ix_vehicle_household (household_id)
);

CREATE TABLE parking_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    active_license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN license_plate ELSE NULL END) STORED,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_parking_vehicle FOREIGN KEY (vehicle_id, license_plate) REFERENCES vehicles(id, license_plate) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_parking_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_parking_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_parking_lifecycle CHECK ((status = 'ACTIVE' AND end_date IS NULL) OR (status = 'INACTIVE' AND end_date IS NOT NULL)),
    UNIQUE KEY uq_parking_active_plate (active_license_plate),
    INDEX ix_parking_vehicle_history (vehicle_id, start_date, id),
    INDEX ix_parking_status_start (status, start_date)
);

