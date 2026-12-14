-- Never guess the household identity of a legacy OWNER.
-- Resolve these accounts explicitly before upgrading a database with legacy data.
DELIMITER $$
DROP PROCEDURE IF EXISTS bluemoon_require_resolved_roles$$
CREATE PROCEDURE bluemoon_require_resolved_roles()
BEGIN
    IF EXISTS (SELECT 1 FROM users WHERE role = 'OWNER') THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Resolve legacy OWNER accounts before applying V11; no accounts were converted';
    END IF;
END$$
DELIMITER ;
CALL bluemoon_require_resolved_roles();
DROP PROCEDURE bluemoon_require_resolved_roles;
ALTER TABLE users MODIFY role ENUM('ADMIN', 'STAFF', 'RESIDENT') NOT NULL;
