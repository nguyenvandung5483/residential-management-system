-- BlueMoon: schema HIEN TAI duy nhat, tuong duong migrations V1-V17.
-- Backend dong goi file nay thanh Flyway baseline B17 khi build.
-- Dung cho database MOI. Database da co Flyway history tiep tuc dung migration nang cap.
-- Khong import file nay len database dang co du lieu; khong chua seed tai khoan/du lieu ca nhan.
-- Thiet ke muc tieu va cac module chua trien khai: BlueMoon_v1.0_Codex_Spec.md.


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `full_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `role` enum('ADMIN','STAFF','RESIDENT') COLLATE utf8mb4_unicode_ci NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `auth_version` bigint NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `email` varchar(254) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`),
  CONSTRAINT `ck_resident_account_phone` CHECK (((`role` in (_utf8mb4'ADMIN',_utf8mb4'STAFF')) or (`phone` is null)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account_management_lock` (
  `id` tinyint NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_account_management_singleton` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apartments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `floor` int NOT NULL,
  `area` decimal(10,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apartments_code` (`code`),
  KEY `ix_apartments_floor` (`floor`),
  CONSTRAINT `ck_apartments_area` CHECK ((`area` > 0)),
  CONSTRAINT `ck_apartments_floor` CHECK ((`floor` between 1 and 30))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `households` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apartment_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `move_in_date` date NOT NULL,
  `move_out_date` date DEFAULT NULL,
  `current_apartment_id` bigint GENERATED ALWAYS AS ((case when (`move_out_date` is null) then `apartment_id` else NULL end)) STORED,
  `note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_households_user` (`user_id`),
  UNIQUE KEY `uk_households_current_apartment` (`current_apartment_id`),
  KEY `ix_households_apartment_dates` (`apartment_id`,`move_in_date`,`move_out_date`),
  CONSTRAINT `fk_households_apartment` FOREIGN KEY (`apartment_id`) REFERENCES `apartments` (`id`),
  CONSTRAINT `fk_households_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `ck_households_dates` CHECK (((`move_out_date` is null) or (`move_out_date` >= `move_in_date`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `residents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `full_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `birth_date` date NOT NULL,
  `gender` enum('MALE','FEMALE','OTHER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `relationship` varchar(60) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `identity_number` varchar(12) COLLATE utf8mb4_unicode_ci NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT '1',
  `note` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `active_head_household_id` bigint GENERATED ALWAYS AS ((case when ((`active` = true) and (`relationship` = _utf8mb4'HEAD')) then `household_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_residents_active_head` (`active_head_household_id`),
  KEY `ix_residents_full_name` (`full_name`),
  KEY `ix_residents_household_active` (`household_id`,`active`),
  UNIQUE KEY `uk_residents_identity_number` (`identity_number`),
  CONSTRAINT `ck_resident_identity` CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c')),
  CONSTRAINT `fk_residents_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `legacy_contact_archive` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `source_type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_id` bigint NOT NULL,
  `email` varchar(254) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `archived_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `residence_requests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `household_id` bigint NOT NULL,
  `resident_id` bigint DEFAULT NULL,
  `request_type` enum('UPDATE_RESIDENT','ADD_RESIDENT','REMOVE_RESIDENT','CHANGE_REPRESENTATIVE','PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE','MOVE_OUT_HOUSEHOLD') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT',
  `request_data` json NOT NULL,
  `before_snapshot` json NOT NULL,
  `reason` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('PENDING','APPROVED','REJECTED','CANCELLED') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `requested_by` bigint NOT NULL,
  `reviewed_by` bigint DEFAULT NULL,
  `review_note` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `reviewed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_contact_request_resident` (`resident_id`),
  KEY `fk_contact_request_requester` (`requested_by`),
  KEY `fk_contact_request_reviewer` (`reviewed_by`),
  KEY `ix_contact_requests_household_status` (`household_id`,`status`,`created_at`),
  CONSTRAINT `fk_contact_request_household` FOREIGN KEY (`household_id`) REFERENCES `households` (`id`),
  CONSTRAINT `fk_contact_request_requester` FOREIGN KEY (`requested_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_contact_request_resident` FOREIGN KEY (`resident_id`) REFERENCES `residents` (`id`),
  CONSTRAINT `fk_contact_request_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;


-- Du lieu ky thuat bat buoc; du lieu nghiep vu va tai khoan do ung dung tao.
INSERT INTO account_management_lock(id) VALUES (1);

CREATE TABLE residence_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NULL,
    household_id BIGINT NULL,
    apartment_id BIGINT NULL,
    event_type ENUM('MOVE_IN','MOVE_OUT','TRANSFER_HOUSEHOLD','TRANSFER_APARTMENT','UPDATE','CHANGE_REPRESENTATIVE','REGISTER_RESIDENCE','END_REGISTRATION') NOT NULL,
    effective_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    before_snapshot JSON NULL,
    after_snapshot JSON NULL,
    recorded_by BIGINT NOT NULL,
    recorded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_residence_events_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_residence_events_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_residence_events_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_residence_events_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    CONSTRAINT ck_residence_events_subject CHECK (resident_id IS NOT NULL OR household_id IS NOT NULL OR apartment_id IS NOT NULL),
    INDEX ix_residence_events_household_date (household_id,effective_date),
    INDEX ix_residence_events_apartment_date (apartment_id,effective_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE residence_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    registration_type ENUM('PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE') NOT NULL,
    status ENUM('ACTIVE','ENDED','CANCELLED') NOT NULL DEFAULT 'ACTIVE',
    start_date DATE NOT NULL,
    end_date DATE NULL,
    address_or_destination VARCHAR(255) NULL,
    reason VARCHAR(500) NOT NULL,
    registered_by BIGINT NOT NULL,
    ended_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_reg_resident FOREIGN KEY (resident_id) REFERENCES residents(id),
    CONSTRAINT fk_reg_household FOREIGN KEY (household_id) REFERENCES households(id),
    CONSTRAINT fk_reg_registered_by FOREIGN KEY (registered_by) REFERENCES users(id),
    CONSTRAINT fk_reg_ended_by FOREIGN KEY (ended_by) REFERENCES users(id),
    CONSTRAINT ck_reg_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT ck_reg_temp_end_date CHECK (registration_type = 'PERMANENT_RESIDENCE' OR end_date IS NOT NULL),
    INDEX ix_reg_household_type_status (household_id, registration_type, status),
    INDEX ix_reg_resident_type_status_dates (resident_id, registration_type, status, start_date, end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
