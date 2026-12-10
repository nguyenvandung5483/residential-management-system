-- V39: Cho phép tách đợt thu riêng (Điện - Nước, Đợt thu riêng/Wifi/Bảo trì) trong cùng tháng và khoản phí định mức theo hộ (BY_HOUSEHOLD)

ALTER TABLE fee_periods
    ADD COLUMN period_type ENUM('MONTHLY_GENERAL', 'UTILITY', 'SPECIAL') NOT NULL DEFAULT 'MONTHLY_GENERAL',
    ADD COLUMN monthly_general_key VARCHAR(16) GENERATED ALWAYS AS (
        CASE WHEN period_type = 'MONTHLY_GENERAL' THEN CONCAT(year, '-', month) ELSE NULL END
    ) STORED,
    DROP INDEX uk_fee_periods_year_month,
    ADD CONSTRAINT uk_fee_periods_monthly_general UNIQUE (monthly_general_key),
    ADD INDEX ix_fee_periods_type_month (period_type, year, month);

ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code_v38,
    DROP CHECK ck_fee_types_method_v38,
    MODIFY calculation_method ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER', 'BY_HOUSEHOLD') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_fee_types_code_v39 CHECK (
        code IN ('SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR', 'ELECTRICITY', 'WATER', 'INTERNET', 'MAINTENANCE', 'EXTRA_FEE')
    ),
    ADD CONSTRAINT ck_fee_types_method_v39 CHECK (
        (code IN ('SERVICE', 'MANAGEMENT') AND calculation_method = 'BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE', 'PARKING_CAR') AND calculation_method = 'BY_VEHICLE') OR
        (code IN ('ELECTRICITY', 'WATER') AND calculation_method = 'BY_METER') OR
        (code IN ('INTERNET', 'MAINTENANCE', 'EXTRA_FEE') AND calculation_method IN ('BY_HOUSEHOLD', 'BY_AREA'))
    );

INSERT IGNORE INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('INTERNET', 'Phí Internet / Wifi', 'Khoản thu Internet/Wifi cố định theo từng hộ gia đình (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL),
    ('MAINTENANCE', 'Phí bảo trì chung cư', 'Khoản thu bảo trì, sửa chữa định kỳ hoặc theo đợt riêng (VNĐ/hộ).', 'BY_HOUSEHOLD', NULL);

ALTER TABLE period_fee_items
    DROP CHECK ck_period_fee_items_unit_v36,
    ADD CONSTRAINT ck_period_fee_items_unit_v39 CHECK (unit IN ('VND/M2/MONTH', 'VND/VEHICLE/MONTH', 'VND/HOUSEHOLD'));

ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_price_v38,
    DROP CHECK ck_invoice_items_amount_v38,
    DROP CHECK ck_invoice_items_unit_v38,
    DROP CHECK ck_invoice_items_quantity_v38,
    MODIFY calculation_method_snapshot ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER', 'BY_HOUSEHOLD') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_invoice_items_price_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND unit_price_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND unit_price_snapshot > 0)
    ),
    ADD CONSTRAINT ck_invoice_items_quantity_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND quantity_snapshot IS NOT NULL AND quantity_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND (quantity_snapshot IS NULL OR quantity_snapshot > 0))
    ),
    ADD CONSTRAINT ck_invoice_items_unit_v39 CHECK (
        (calculation_method_snapshot = 'BY_AREA' AND unit_snapshot = 'VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot = area_snapshot)) OR
        (calculation_method_snapshot = 'BY_VEHICLE' AND unit_snapshot = 'VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot > 0 AND quantity_snapshot = FLOOR(quantity_snapshot)) OR
        (calculation_method_snapshot = 'BY_HOUSEHOLD' AND unit_snapshot = 'VND/HOUSEHOLD'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot = 1.00) OR
        (calculation_method_snapshot = 'BY_METER' AND unit_snapshot IN ('VND/kWh', 'VND/m3'))
    ),
    ADD CONSTRAINT ck_invoice_items_amount_v39 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND amount >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND amount > 0 AND amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0))
    );
