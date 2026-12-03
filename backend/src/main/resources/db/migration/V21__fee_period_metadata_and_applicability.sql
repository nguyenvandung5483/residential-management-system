-- No fabricated start/end or issuance data.
ALTER TABLE fee_periods ADD COLUMN name VARCHAR(150) NULL, ADD COLUMN description VARCHAR(500) NULL;
UPDATE fee_periods SET name=CONCAT('Thu phí chung cư tháng ',LPAD(month,2,'0'),'/',LPAD(year,4,'0')) WHERE name IS NULL;
ALTER TABLE fee_periods MODIFY COLUMN name VARCHAR(150) NOT NULL,
    ADD CONSTRAINT ck_fee_period_name CHECK (CHAR_LENGTH(TRIM(name)) > 0);
-- Explicit removal is distinct from a fee that has not been configured yet.
ALTER TABLE period_fee_items ADD COLUMN applicable BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT ck_period_fee_applicable CHECK (applicable IN (0,1)),
    ADD INDEX ix_period_fee_applicable (fee_period_id,applicable);
