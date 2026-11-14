CREATE TABLE account_management_lock (
    id TINYINT NOT NULL PRIMARY KEY,
    CONSTRAINT ck_account_management_singleton CHECK (id = 1)
) ENGINE=InnoDB;

INSERT INTO account_management_lock (id) VALUES (1);
