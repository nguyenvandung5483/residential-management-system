ALTER TABLE residence_requests
    MODIFY request_type ENUM('UPDATE_RESIDENT','ADD_RESIDENT','REMOVE_RESIDENT','CHANGE_REPRESENTATIVE',
        'PERMANENT_RESIDENCE','TEMPORARY_RESIDENCE','TEMPORARY_ABSENCE','MOVE_OUT_HOUSEHOLD',
        'REGISTER_VEHICLE','STOP_VEHICLE') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'UPDATE_RESIDENT',
    ADD COLUMN vehicle_id BIGINT NULL,
    ADD COLUMN parking_registration_id BIGINT NULL,
    ADD CONSTRAINT fk_request_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_request_parking FOREIGN KEY (parking_registration_id) REFERENCES parking_registrations(id) ON DELETE RESTRICT,
    ADD INDEX ix_requests_type_status (request_type, status, id);

CREATE TABLE request_result_notifications (
    request_id BIGINT NOT NULL PRIMARY KEY,
    recipient_user_id BIGINT NOT NULL,
    message VARCHAR(1000) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_request_result_request FOREIGN KEY (request_id) REFERENCES residence_requests(id) ON DELETE RESTRICT,
    CONSTRAINT fk_request_result_user FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX ix_request_result_recipient (recipient_user_id, created_at, request_id)
);
