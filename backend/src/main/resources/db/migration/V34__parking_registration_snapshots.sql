ALTER TABLE parking_registrations
    ADD COLUMN household_id BIGINT NULL,
    ADD COLUMN vehicle_type VARCHAR(20) NULL;
UPDATE parking_registrations p JOIN vehicles v ON v.id = p.vehicle_id
SET p.household_id = v.household_id, p.vehicle_type = v.vehicle_type;
ALTER TABLE parking_registrations
    MODIFY household_id BIGINT NOT NULL,
    MODIFY vehicle_type VARCHAR(20) NOT NULL,
    DROP FOREIGN KEY fk_parking_vehicle,
    ADD CONSTRAINT fk_parking_vehicle_identity FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_parking_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT ck_parking_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR')),
    ADD CONSTRAINT ck_parking_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$'),
    ADD INDEX ix_parking_household (household_id, start_date);
