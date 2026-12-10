ALTER TABLE fee_types
    DROP CHECK ck_fee_types_code,
    DROP CHECK ck_fee_types_method,
    MODIFY calculation_method ENUM('BY_AREA','BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN default_unit_price DECIMAL(15,2) NULL,
    ADD CONSTRAINT ck_fee_types_code_v36 CHECK (code IN ('SERVICE','MANAGEMENT','PARKING_MOTORBIKE','PARKING_CAR')),
    ADD CONSTRAINT ck_fee_types_method_v36 CHECK (
        (code IN ('SERVICE','MANAGEMENT') AND calculation_method='BY_AREA') OR
        (code IN ('PARKING_MOTORBIKE','PARKING_CAR') AND calculation_method='BY_VEHICLE')),
    ADD CONSTRAINT ck_fee_types_default_price CHECK (default_unit_price IS NULL OR default_unit_price>0);

INSERT INTO fee_types(code,name,description,calculation_method,default_unit_price) VALUES
('PARKING_MOTORBIKE','Phí gửi xe máy','Bao gồm xe máy điện. Gửi ít nhất một ngày trong tháng tính đủ tháng.','BY_VEHICLE',70000.00),
('PARKING_CAR','Phí gửi ô tô','Gửi ít nhất một ngày trong tháng tính đủ tháng.','BY_VEHICLE',1200000.00);

ALTER TABLE period_fee_items
    DROP CHECK ck_period_fee_items_unit,
    ADD CONSTRAINT ck_period_fee_items_unit_v36 CHECK (unit IN ('VND/M2/MONTH','VND/VEHICLE/MONTH'));

ALTER TABLE invoice_items
    ADD COLUMN calculation_method_snapshot ENUM('BY_AREA','BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA',
    ADD COLUMN quantity_snapshot DECIMAL(10,2) NULL;
UPDATE invoice_items SET quantity_snapshot=area_snapshot;
ALTER TABLE invoice_items
    DROP CHECK ck_invoice_items_unit,
    DROP CHECK ck_invoice_items_amount_snapshot,
    ADD CONSTRAINT ck_invoice_items_unit_v36 CHECK (
        (calculation_method_snapshot='BY_AREA' AND unit_snapshot='VND/M2/MONTH'
            AND (quantity_snapshot IS NULL OR quantity_snapshot=area_snapshot)) OR
        (calculation_method_snapshot='BY_VEHICLE' AND unit_snapshot='VND/VEHICLE/MONTH'
            AND quantity_snapshot IS NOT NULL AND quantity_snapshot>0 AND quantity_snapshot=FLOOR(quantity_snapshot))),
    ADD CONSTRAINT ck_invoice_items_quantity CHECK (quantity_snapshot IS NULL OR quantity_snapshot>0),
    ADD CONSTRAINT ck_invoice_items_amount_v36 CHECK (amount=ROUND(COALESCE(quantity_snapshot,area_snapshot)*unit_price_snapshot,0));

CREATE INDEX ix_parking_monthly ON parking_registrations(household_id,vehicle_type,start_date,end_date,license_plate);
