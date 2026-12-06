-- Give the NDLS -> AGC -> JP connection a 50 minute transfer from 12009
-- (45 minutes from 12002), satisfying the configured 45 minute minimum buffer.

UPDATE train_stops
SET departure_time = '10:10:00'
WHERE train_id = 9 AND stop_number = 1 AND departure_time = '10:00:00';
