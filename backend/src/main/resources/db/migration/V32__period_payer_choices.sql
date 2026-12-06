CREATE TABLE fee_period_payer_choices (
    fee_period_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    option_key VARCHAR(80) NOT NULL,
    household_id BIGINT NULL,
    responsible_user_id BIGINT NULL,
    representative_resident_id BIGINT NULL,
    cutoff_date DATE NOT NULL,
    confirmed_by BIGINT NOT NULL,
    confirmed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (fee_period_id, apartment_id),
    FOREIGN KEY (fee_period_id) REFERENCES fee_periods(id),
    FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    FOREIGN KEY (household_id) REFERENCES households(id),
    FOREIGN KEY (responsible_user_id) REFERENCES users(id),
    FOREIGN KEY (representative_resident_id) REFERENCES residents(id),
    FOREIGN KEY (confirmed_by) REFERENCES users(id)
);
