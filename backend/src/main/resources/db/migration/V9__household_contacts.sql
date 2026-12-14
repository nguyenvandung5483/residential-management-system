-- Keep legacy contact values for review before removing the resident email column.
CREATE TABLE legacy_contact_archive (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_type VARCHAR(20) NOT NULL,
    source_id BIGINT NOT NULL,
    email VARCHAR(254) NULL,
    phone VARCHAR(20) NULL,
    archived_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO legacy_contact_archive(source_type, source_id, email, phone)
SELECT 'RESIDENT', id, email, phone FROM residents WHERE email IS NOT NULL;
INSERT INTO legacy_contact_archive(source_type, source_id, email, phone)
SELECT 'USER', id, email, phone FROM users WHERE role NOT IN ('ADMIN','STAFF') AND phone IS NOT NULL;

ALTER TABLE households ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT uk_households_user UNIQUE(user_id),
    ADD CONSTRAINT fk_households_user FOREIGN KEY(user_id) REFERENCES users(id);

-- Only associate an existing RESIDENT account when exactly one household matches.
UPDATE households h
JOIN apartments a ON a.id = h.apartment_id
JOIN users u ON u.id = a.owner_user_id AND u.role = 'RESIDENT'
JOIN (SELECT a2.owner_user_id FROM households h2 JOIN apartments a2 ON a2.id=h2.apartment_id
      GROUP BY a2.owner_user_id HAVING COUNT(*)=1) unique_owner ON unique_owner.owner_user_id=u.id
SET h.user_id=u.id;

UPDATE residents r JOIN households h ON h.representative_resident_id=r.id
SET r.relationship='HEAD';
UPDATE users u JOIN households h ON h.user_id=u.id
JOIN residents r ON r.id=h.representative_resident_id
SET u.email=COALESCE(u.email,r.email), r.phone=COALESCE(r.phone,u.phone);
UPDATE users SET phone=NULL WHERE role NOT IN ('ADMIN','STAFF');
ALTER TABLE users ADD CONSTRAINT ck_resident_account_phone CHECK(role IN ('ADMIN','STAFF') OR phone IS NULL);
ALTER TABLE residents DROP COLUMN email;

-- At most one current HEAD per household; the service also checks at least one.
ALTER TABLE residents ADD COLUMN active_head_household_id BIGINT GENERATED ALWAYS AS (
    CASE WHEN relationship='HEAD' AND status <> 'MOVED_OUT' THEN household_id ELSE NULL END
) STORED, ADD CONSTRAINT uk_residents_active_head UNIQUE(active_head_household_id);
