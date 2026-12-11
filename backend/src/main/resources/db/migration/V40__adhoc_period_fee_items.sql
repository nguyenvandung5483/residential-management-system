-- V40: Cho phép đặt tên khoản thu riêng trên từng đợt thu đột xuất (custom_name) và seed sẵn mã EXTRA_FEE

ALTER TABLE period_fee_items
    ADD COLUMN custom_name VARCHAR(120) NULL;

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('EXTRA_FEE', 'Khoản thu đột xuất', 'Khoản thu phát sinh đột xuất theo từng đợt riêng (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL);
