-- Run manually in MySQL when preparing the local database.
-- Application tables are created only by backend Flyway migrations.
CREATE DATABASE IF NOT EXISTS bluemoon
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
