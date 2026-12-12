-- Retain historical references while removing Internet/Wifi from new collections.
UPDATE fee_types SET active = FALSE WHERE code = 'INTERNET';
