-- Validate legacy data before changing constraints. Never synthesize identities.
DROP PROCEDURE IF EXISTS validate_intake_identities;
DELIMITER $$
CREATE PROCEDURE validate_intake_identities()
BEGIN
 IF EXISTS (SELECT 1 FROM residents WHERE identity_number IS NULL OR NOT REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c')) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'V16: correct missing or invalid identities using verified documents before migration';
 END IF;
 IF EXISTS (SELECT identity_number FROM residents GROUP BY identity_number HAVING COUNT(*) > 1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'V16: resolve duplicate identities while preserving residence history';
 END IF;
END$$
DELIMITER ;
CALL validate_intake_identities();
DROP PROCEDURE validate_intake_identities;
ALTER TABLE residents
 DROP INDEX uk_residents_active_identity_number,
 DROP INDEX ix_residents_identity_number,
 DROP COLUMN active_identity_number,
 MODIFY COLUMN identity_number VARCHAR(12) NOT NULL,
 ADD UNIQUE KEY uk_residents_identity_number (identity_number),
 ADD CONSTRAINT ck_resident_identity CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c'));
