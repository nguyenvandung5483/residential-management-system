-- Retain legacy schedule/settings tables as archives; runtime no longer reads or writes them.
ALTER TABLE fee_periods ADD COLUMN due_date DATE NULL;
UPDATE fee_periods p JOIN fee_period_schedules s ON s.fee_period_id=p.id
    SET p.due_date=s.due_date WHERE p.due_date IS NULL;
-- Old periods without a finalized schedule stay NULL until explicitly configured.
-- Do not invent deadlines, starts, ends, or rewrite inconsistent historical dates.
ALTER TABLE fee_period_timing_changes
    ADD COLUMN previous_due_date DATE NULL,
    ADD COLUMN new_due_date DATE NULL;
