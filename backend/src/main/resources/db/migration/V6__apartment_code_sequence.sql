CREATE TABLE apartment_code_sequence (id INT PRIMARY KEY, next_value BIGINT NOT NULL);
INSERT INTO apartment_code_sequence(id, next_value)
SELECT 1, COALESCE(MAX(CAST(SUBSTRING(code, 4) AS UNSIGNED)), 0) + 1
FROM apartments WHERE code REGEXP '^CH-[0-9]+$';
