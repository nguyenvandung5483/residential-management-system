ALTER TABLE period_fee_items MODIFY COLUMN custom_name VARCHAR(150) NULL;

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price)
VALUES ('EXTRA_FEE', 'Phí khác', 'Khoản thu có tên riêng theo từng đợt thu.', 'BY_HOUSEHOLD', NULL);

UPDATE fee_types SET name = 'Phí khác' WHERE code = 'EXTRA_FEE';
