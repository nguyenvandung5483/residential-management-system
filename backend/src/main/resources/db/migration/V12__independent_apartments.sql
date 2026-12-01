ALTER TABLE apartments
    DROP FOREIGN KEY fk_apartment_owner,
    DROP INDEX ix_apartment_owner,
    DROP CHECK ck_apartments_area,
    DROP CHECK ck_apartments_floor,
    DROP COLUMN owner_user_id,
    DROP COLUMN payer_address,
    DROP COLUMN payer_phone,
    DROP COLUMN payer_name,
    DROP COLUMN status;

ALTER TABLE apartments
    MODIFY COLUMN area DECIMAL(10,2) NOT NULL,
    ADD CONSTRAINT ck_apartments_floor CHECK (floor BETWEEN 1 AND 30),
    ADD CONSTRAINT ck_apartments_area CHECK (area > 0);

DROP TABLE apartment_code_sequence;
