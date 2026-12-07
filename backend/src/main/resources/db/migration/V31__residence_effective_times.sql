-- Legacy dates remain unknown until explicitly confirmed; never invent midnight.
ALTER TABLE residence_events ADD COLUMN effective_at DATETIME(6) NULL AFTER effective_date;

CREATE TABLE residence_effective_time_confirmations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    residence_event_id BIGINT NOT NULL,
    effective_at DATETIME(6) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    confirmed_by BIGINT NOT NULL,
    confirmed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_residence_time_confirmation UNIQUE (residence_event_id),
    CONSTRAINT fk_residence_time_event FOREIGN KEY (residence_event_id) REFERENCES residence_events(id),
    CONSTRAINT fk_residence_time_actor FOREIGN KEY (confirmed_by) REFERENCES users(id)
);
