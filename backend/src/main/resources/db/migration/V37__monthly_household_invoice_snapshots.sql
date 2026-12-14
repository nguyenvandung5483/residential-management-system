-- Existing periods keep their original payer and issuance rules.
ALTER TABLE fee_periods ADD COLUMN billing_version INT NOT NULL DEFAULT 1;
ALTER TABLE fee_periods ADD CONSTRAINT ck_fee_period_billing_version CHECK (billing_version IN (1,2));
-- A separate invoice per household prevents transferring an old household's parking debt.
ALTER TABLE invoices ADD CONSTRAINT uk_invoices_household_period UNIQUE (household_id,fee_period_id);
CREATE INDEX ix_invoices_apartment_period ON invoices(apartment_id,fee_period_id);
ALTER TABLE invoices DROP INDEX uk_invoices_apartment_period;
ALTER TABLE invoice_items ADD COLUMN vehicles_snapshot JSON NULL;
