-- Adds a feeder connection so the alternative journey planner has a
-- demonstrable two-leg route (e.g. NDLS -> AGC -> JP) with a valid buffer.

INSERT INTO trains(id, number, name, train_type) VALUES
 (9,'12413','Agra Ajmer Express','SUPERFAST')
ON CONFLICT (id) DO NOTHING;
SELECT setval(pg_get_serial_sequence('trains','id'), (SELECT max(id) FROM trains));

INSERT INTO train_stops(train_id, station_id, stop_number, arrival_time, departure_time, distance_km, halt_minutes) VALUES
 (9,(SELECT id FROM stations WHERE code='AGC'),1,NULL,'10:00:00',0,0),
 (9,(SELECT id FROM stations WHERE code='JP'),2,'12:30:00','12:40:00',280,10),
 (9,(SELECT id FROM stations WHERE code='AII'),3,'14:20:00','14:20:00',430,0)
ON CONFLICT (train_id, stop_number) DO NOTHING;

INSERT INTO train_schedules(train_id, journey_date, status, delay_minutes)
SELECT 9, d::date, 'ON_TIME', 0
FROM generate_series(CURRENT_DATE, CURRENT_DATE + INTERVAL '45 days', INTERVAL '1 day') d
ON CONFLICT (train_id, journey_date) DO NOTHING;

INSERT INTO coaches(train_id, class_code, coach_number, seat_rows, seats_per_row, position_note)
SELECT 9, c.class_code, '12413-' || c.class_code || '-' || n::text, 6, 4,
       'Demonstration coach position (not live railway data)'
FROM (VALUES ('SL'), ('3A'), ('2A')) AS c(class_code)
CROSS JOIN generate_series(1, 2) AS n
ON CONFLICT (train_id, coach_number) DO NOTHING;

INSERT INTO seats(coach_id, seat_number, seat_type)
SELECT co.id, g::text,
       CASE WHEN (g - 1) % 4 IN (0, 3) THEN 'WINDOW' ELSE 'AISLE' END
FROM coaches co
CROSS JOIN generate_series(1, 24) AS g
WHERE co.train_id = 9
ON CONFLICT (coach_id, seat_number) DO NOTHING;
