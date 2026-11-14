ALTER TABLE users MODIFY role ENUM('ADMIN', 'STAFF', 'OWNER') NOT NULL;
ALTER TABLE apartments ADD owner_user_id BIGINT NULL,
    ADD CONSTRAINT fk_apartment_owner FOREIGN KEY (owner_user_id) REFERENCES users(id),
    ADD INDEX ix_apartment_owner (owner_user_id);
