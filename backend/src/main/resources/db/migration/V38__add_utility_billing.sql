-- V38: Quản lý chỉ số & Thanh toán Điện - Nước theo bậc thang (BY_METER)

CREATE TABLE utility_tariffs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    utility_type VARCHAR(20) NOT NULL,
    tier_order INT NOT NULL,
    from_value DECIMAL(12,2) NOT NULL,
    to_value DECIMAL(12,2) NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    vat_rate DECIMAL(5,2) NOT NULL DEFAULT 8.00,
    env_fee_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_utility_tariffs_type CHECK (utility_type IN ('ELECTRICITY', 'WATER')),
    CONSTRAINT ck_utility_tariffs_tier CHECK (tier_order >= 1),
    CONSTRAINT ck_utility_tariffs_from CHECK (from_value >= 0),
    CONSTRAINT ck_utility_tariffs_range CHECK (to_value IS NULL OR to_value > from_value),
    CONSTRAINT ck_utility_tariffs_price CHECK (unit_price > 0),
    CONSTRAINT ck_utility_tariffs_vat CHECK (vat_rate >= 0),
    CONSTRAINT ck_utility_tariffs_env CHECK (env_fee_rate >= 0),
    CONSTRAINT ck_utility_tariffs_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    INDEX ix_utility_tariffs_lookup (utility_type, is_active, effective_from, tier_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE utility_meter_readings (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    fee_period_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    utility_type VARCHAR(20) NOT NULL,
    previous_reading DECIMAL(12,2) NOT NULL,
    current_reading DECIMAL(12,2) NOT NULL,
    consumption DECIMAL(12,2) NOT NULL,
    is_meter_reset BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(255) NULL,
    recorded_by BIGINT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_utility_reading_period_apt_type UNIQUE (fee_period_id, apartment_id, utility_type),
    CONSTRAINT fk_utility_readings_period FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_household FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_utility_readings_user FOREIGN KEY (recorded_by) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_utility_readings_type CHECK (utility_type IN ('ELECTRICITY', 'WATER')),
    CONSTRAINT ck_utility_readings_prev CHECK (previous_reading >= 0),
    CONSTRAINT ck_utility_readings_curr CHECK (current_reading >= 0),
    CONSTRAINT ck_utility_readings_cons CHECK (consumption >= 0),
    CONSTRAINT ck_utility_readings_meter CHECK (
        (is_meter_reset = TRUE AND consumption = current_reading) OR
        (is_meter_reset = FALSE AND current_reading >= previous_reading AND consumption = current_reading - previous_reading)
    ),
    INDEX ix_utility_readings_household (household_id, fee_period_id),
    INDEX ix_utility_readings_apt_type (apartment_id, utility_type, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code_v36,
    DROP CHECK ck_fee_types_method_v36,
    MODIFY calculation_method ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER') NOT NULL DEFAULT 'BY_AREA',
    ADD CONSTRAINT ck_fee_types_code_v38 CHECK (code IN ('SERVICE', 'MANAGEMENT', 'PARKING_MOTORBIKE', 'PARKING_CAR', 'ELECTRICITY', 'WATER')),
    ADD CONSTRAINT ck_fee_types_method_v38 CHECK (
        (code IN ('SERVICE', 'MANAGEMENT') AND calculation_method = 'BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE', 'PARKING_CAR') AND calculation_method = 'BY_VEHICLE') OR
        (code IN ('ELECTRICITY', 'WATER') AND calculation_method = 'BY_METER')
    );

INSERT INTO fee_types (code, name, description, calculation_method, default_unit_price) VALUES
    ('ELECTRICITY', 'Tiền điện sinh hoạt', 'Tính theo chỉ số công tơ điện bậc thang (kWh) và thuế VAT.', 'BY_METER', NULL),
    ('WATER', 'Tiền nước sạch sinh hoạt', 'Tính theo chỉ số đồng hồ nước bậc thang (m3), phí BVMT và thuế VAT.', 'BY_METER', NULL);

ALTER TABLE invoices
    DROP CHECK ck_invoices_total,
    ADD CONSTRAINT ck_invoices_total_v38 CHECK (total_amount >= 0);

ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_price,
    DROP CHECK ck_invoice_items_amount,
    DROP CHECK ck_invoice_items_unit_v36,
    DROP CHECK ck_invoice_items_quantity,
    DROP CHECK ck_invoice_items_amount_v36,
    MODIFY calculation_method_snapshot ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN tier_breakdown_json TEXT NULL,
    ADD CONSTRAINT ck_invoice_items_price_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND unit_price_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND unit_price_snapshot > 0)
    ),
    ADD CONSTRAINT ck_invoice_items_quantity_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND quantity_snapshot IS NOT NULL AND quantity_snapshot >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND (quantity_snapshot IS NULL OR quantity_snapshot > 0))
    ),
    ADD CONSTRAINT ck_invoice_items_unit_v38 CHECK (
        (calculation_method_snapshot = 'BY_AREA' AND unit_snapshot = 'VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot = area_snapshot)) OR
        (calculation_method_snapshot = 'BY_VEHICLE' AND unit_snapshot = 'VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot > 0 AND quantity_snapshot = FLOOR(quantity_snapshot)) OR
        (calculation_method_snapshot = 'BY_METER' AND unit_snapshot IN ('VND/kWh', 'VND/m3'))
    ),
    ADD CONSTRAINT ck_invoice_items_amount_v38 CHECK (
        (calculation_method_snapshot = 'BY_METER' AND amount >= 0) OR
        (calculation_method_snapshot <> 'BY_METER' AND amount > 0 AND amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0))
    );

-- Biểu giá bậc thang Điện sinh hoạt mặc định (VAT 8%, BVMT 0%)
INSERT INTO utility_tariffs (utility_type, tier_order, from_value, to_value, unit_price, vat_rate, env_fee_rate, effective_from, effective_to, is_active) VALUES
    ('ELECTRICITY', 1,   0.00,  50.00, 1893.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 2,  50.00, 100.00, 1956.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 3, 100.00, 200.00, 2271.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 4, 200.00, 300.00, 2860.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 5, 300.00, 400.00, 3197.00, 8.00, 0.00, '2025-01-01', NULL, TRUE),
    ('ELECTRICITY', 6, 400.00,   NULL, 3302.00, 8.00, 0.00, '2025-01-01', NULL, TRUE);

-- Biểu giá bậc thang Nước sạch sinh hoạt mặc định (VAT 5%, BVMT 10%)
INSERT INTO utility_tariffs (utility_type, tier_order, from_value, to_value, unit_price, vat_rate, env_fee_rate, effective_from, effective_to, is_active) VALUES
    ('WATER', 1,  0.00, 10.00,  8500.00, 5.00, 10.00, '2025-01-01', NULL, TRUE),
    ('WATER', 2, 10.00, 20.00,  9900.00, 5.00, 10.00, '2025-01-01', NULL, TRUE),
    ('WATER', 3, 20.00, 30.00, 16000.00, 5.00, 10.00, '2025-01-01', NULL, TRUE),
    ('WATER', 4, 30.00,  NULL, 27000.00, 5.00, 10.00, '2025-01-01', NULL, TRUE);

-- Seed dữ liệu mẫu chỉ số điện/nước cho kỳ thu đã đóng gần nhất (nếu DB đang có dữ liệu hộ & kỳ trước)
INSERT IGNORE INTO utility_meter_readings (
    fee_period_id, apartment_id, household_id, utility_type,
    previous_reading, current_reading, consumption, is_meter_reset, note, recorded_by
)
SELECT
    prev_period.id,
    h.apartment_id,
    h.id,
    t.utility_type,
    ROUND((h.apartment_id * 100) + (CASE WHEN t.utility_type = 'ELECTRICITY' THEN 120 ELSE 12 END), 2),
    ROUND((h.apartment_id * 100) + (CASE WHEN t.utility_type = 'ELECTRICITY' THEN 275 ELSE 28 END), 2),
    CASE WHEN t.utility_type = 'ELECTRICITY' THEN 155.00 ELSE 16.00 END,
    FALSE,
    'Chỉ số kỳ trước (dữ liệu khởi tạo mẫu)',
    NULL
FROM (
    SELECT id FROM fee_periods
    WHERE status = 'CLOSED'
    ORDER BY year DESC, month DESC
    LIMIT 1
) prev_period
JOIN households h ON h.move_out_date IS NULL
JOIN (SELECT 'ELECTRICITY' AS utility_type UNION ALL SELECT 'WATER') t;
