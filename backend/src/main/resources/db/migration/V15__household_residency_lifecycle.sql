DELIMITER $$
DROP PROCEDURE IF EXISTS bluemoon_require_phase7_ready$$
CREATE PROCEDURE bluemoon_require_phase7_ready()
BEGIN
    IF EXISTS (SELECT 1 FROM households WHERE apartment_id IS NULL OR user_id IS NULL OR move_in_date IS NULL) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Resolve households missing apartment_id, user_id, or move_in_date before applying V15';
    END IF;
    IF EXISTS (SELECT 1 FROM residents WHERE household_id IS NULL OR date_of_birth IS NULL OR gender IS NULL) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Resolve residents missing household_id, date_of_birth, or gender before applying V15';
    END IF;
    IF EXISTS (
        SELECT 1
        FROM households h
        WHERE h.status = 'ACTIVE'
          AND (
              SELECT COUNT(*)
              FROM residents r
              WHERE r.household_id = h.id
                AND r.status <> 'MOVED_OUT'
                AND UPPER(TRIM(r.relationship)) IN ('HEAD', 'CHỦ HỘ', 'CHU HO')
          ) <> 1
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Each active household must have exactly one residing HEAD before applying V15';
    END IF;
    IF EXISTS (
        SELECT UPPER(TRIM(r.national_id)) AS normalized_id
        FROM residents r
        JOIN households h ON h.id = r.household_id
        WHERE h.status = 'ACTIVE'
          AND r.status <> 'MOVED_OUT'
          AND NULLIF(UPPER(TRIM(r.national_id)), '') IS NOT NULL
        GROUP BY UPPER(TRIM(r.national_id))
        HAVING COUNT(*) > 1
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Resolve duplicate active identity numbers before applying V15';
    END IF;
END$$
DELIMITER ;
CALL bluemoon_require_phase7_ready();
DROP PROCEDURE bluemoon_require_phase7_ready;

ALTER TABLE households
    DROP FOREIGN KEY fk_households_representative_member,
    DROP FOREIGN KEY fk_households_representative,
    DROP FOREIGN KEY fk_households_apartment,
    DROP FOREIGN KEY fk_households_user,
    ADD COLUMN move_out_date DATE NULL AFTER move_in_date;

UPDATE households
SET move_out_date = GREATEST(move_in_date, DATE(updated_at))
WHERE status = 'INACTIVE' AND move_out_date IS NULL;

ALTER TABLE households
    DROP INDEX uk_households_code,
    DROP INDEX uk_households_apartment,
    DROP INDEX uk_households_representative,
    DROP INDEX ix_households_status,
    DROP INDEX fk_households_representative_member,
    DROP COLUMN code,
    DROP COLUMN representative_resident_id,
    DROP COLUMN status,
    MODIFY COLUMN apartment_id BIGINT NOT NULL,
    MODIFY COLUMN user_id BIGINT NOT NULL AFTER apartment_id,
    MODIFY COLUMN move_in_date DATE NOT NULL,
    ADD COLUMN current_apartment_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN move_out_date IS NULL THEN apartment_id ELSE NULL END
    ) STORED AFTER move_out_date,
    ADD UNIQUE KEY uk_households_current_apartment (current_apartment_id),
    ADD KEY ix_households_apartment_dates (apartment_id, move_in_date, move_out_date),
    ADD CONSTRAINT fk_households_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    ADD CONSTRAINT fk_households_user FOREIGN KEY (user_id) REFERENCES users (id),
    ADD CONSTRAINT ck_households_dates CHECK (move_out_date IS NULL OR move_out_date >= move_in_date);

DROP TABLE household_code_sequence;

ALTER TABLE residents
    DROP FOREIGN KEY fk_residents_household,
    DROP INDEX uk_residents_active_head,
    DROP INDEX uk_residents_national_id,
    DROP INDEX uk_residents_id_household,
    DROP INDEX ix_residents_status,
    DROP COLUMN active_head_household_id,
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER national_id;

UPDATE residents r
JOIN households h ON h.id = r.household_id
SET r.national_id = NULLIF(UPPER(TRIM(r.national_id)), ''),
    r.relationship = CASE
        WHEN UPPER(TRIM(r.relationship)) IN ('HEAD', 'CHỦ HỘ', 'CHU HO') THEN 'HEAD'
        ELSE TRIM(r.relationship)
    END,
    r.active = CASE
        WHEN h.move_out_date IS NULL AND r.status <> 'MOVED_OUT' THEN TRUE
        ELSE FALSE
    END;

ALTER TABLE residents
    MODIFY COLUMN household_id BIGINT NOT NULL,
    CHANGE COLUMN date_of_birth birth_date DATE NOT NULL,
    MODIFY COLUMN gender ENUM('MALE', 'FEMALE', 'OTHER') NOT NULL,
    CHANGE COLUMN national_id identity_number VARCHAR(32) NULL,
    DROP COLUMN status,
    MODIFY COLUMN note VARCHAR(255) NULL AFTER active,
    ADD COLUMN active_head_household_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN active = TRUE AND relationship = 'HEAD' THEN household_id ELSE NULL END
    ) STORED AFTER updated_at,
    ADD COLUMN active_identity_number VARCHAR(32) GENERATED ALWAYS AS (
        CASE WHEN active = TRUE THEN identity_number ELSE NULL END
    ) STORED AFTER active_head_household_id,
    ADD UNIQUE KEY uk_residents_active_head (active_head_household_id),
    ADD UNIQUE KEY uk_residents_active_identity_number (active_identity_number),
    ADD KEY ix_residents_household_active (household_id, active),
    ADD KEY ix_residents_identity_number (identity_number),
    ADD CONSTRAINT fk_residents_household FOREIGN KEY (household_id) REFERENCES households (id),
    DROP INDEX ix_residents_household;
