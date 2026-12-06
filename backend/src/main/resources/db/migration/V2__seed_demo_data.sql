-- Demonstration data only. These are fictional schedules and fares and
-- MUST NOT be treated as real Indian Railways/IRCTC records.

INSERT INTO roles(name) VALUES ('ROLE_USER'), ('ROLE_ADMIN') ON CONFLICT (name) DO NOTHING;

INSERT INTO stations(code, name, city, state) VALUES
 ('NDLS','New Delhi','Delhi','Delhi'),
 ('MUT','Meerut City','Meerut','Uttar Pradesh'),
 ('JP','Jaipur Junction','Jaipur','Rajasthan'),
 ('AII','Ajmer Junction','Ajmer','Rajasthan'),
 ('AGC','Agra Cantt','Agra','Uttar Pradesh'),
 ('CNB','Kanpur Central','Kanpur','Uttar Pradesh'),
 ('LKO','Lucknow Charbagh','Lucknow','Uttar Pradesh'),
 ('BCT','Mumbai Central','Mumbai','Maharashtra'),
 ('HWH','Howrah Junction','Howrah','West Bengal'),
 ('MAS','Chennai Central','Chennai','Tamil Nadu'),
 ('SBC','KSR Bengaluru','Bengaluru','Karnataka'),
 ('ADI','Ahmedabad Junction','Ahmedabad','Gujarat'),
 ('ASR','Amritsar Junction','Amritsar','Punjab'),
 ('PUNE','Pune Junction','Pune','Maharashtra')
ON CONFLICT (code) DO NOTHING;

INSERT INTO trains(id, number, name, train_type) VALUES
 (1,'12009','Meerut Shatabdi','SHATABDI'),
 (2,'12958','Swarna Jayanti Rajdhani','RAJDHANI'),
 (3,'12951','Mumbai Rajdhani','RAJDHANI'),
 (4,'12002','Agra Shatabdi','SHATABDI'),
 (5,'12137','Punjab Mail','SUPERFAST'),
 (6,'12986','Double Decker Express','SUPERFAST'),
 (7,'12213','Pink Line Express','SUPERFAST'),
 (8,'12627','Karnataka Express','SUPERFAST')
ON CONFLICT (id) DO NOTHING;
SELECT setval(pg_get_serial_sequence('trains','id'), (SELECT max(id) FROM trains));

-- stop_number, arrival, departure, distance (km), halt (minutes)
INSERT INTO train_stops(train_id, station_id, stop_number, arrival_time, departure_time, distance_km, halt_minutes) VALUES
 (1,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'06:30:00',0,0),
 (1,(SELECT id FROM stations WHERE code='MUT'),2,'07:45:00','07:50:00',135,5),
 (1,(SELECT id FROM stations WHERE code='AGC'),3,'09:20:00','09:20:00',300,0),
 (2,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'16:55:00',0,0),
 (2,(SELECT id FROM stations WHERE code='CNB'),2,'20:35:00','20:45:00',440,10),
 (2,(SELECT id FROM stations WHERE code='LKO'),3,'23:30:00','23:40:00',628,10),
 (3,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'17:10:00',0,0),
 (3,(SELECT id FROM stations WHERE code='CNB'),2,'20:50:00','21:00:00',440,10),
 (3,(SELECT id FROM stations WHERE code='BCT'),3,'08:35:00','08:35:00',1386,0),
 (4,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'07:20:00',0,0),
 (4,(SELECT id FROM stations WHERE code='AGC'),2,'09:25:00','09:30:00',195,5),
 (4,(SELECT id FROM stations WHERE code='CNB'),3,'12:40:00','12:40:00',440,0),
 (5,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'19:15:00',0,0),
 (5,(SELECT id FROM stations WHERE code='AGC'),2,'22:20:00','22:30:00',195,10),
 (5,(SELECT id FROM stations WHERE code='CNB'),3,'01:35:00','01:45:00',440,10),
 (5,(SELECT id FROM stations WHERE code='LKO'),4,'04:30:00','04:30:00',628,0),
 (6,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'15:10:00',0,0),
 (6,(SELECT id FROM stations WHERE code='JP'),2,'18:35:00','18:45:00',320,10),
 (6,(SELECT id FROM stations WHERE code='AII'),3,'20:20:00','20:20:00',450,0),
 (7,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'20:00:00',0,0),
 (7,(SELECT id FROM stations WHERE code='JP'),2,'23:55:00','00:10:00',320,15),
 (7,(SELECT id FROM stations WHERE code='AII'),3,'02:15:00','02:25:00',450,10),
 (7,(SELECT id FROM stations WHERE code='ADI'),4,'06:00:00','06:00:00',850,0),
 (8,(SELECT id FROM stations WHERE code='NDLS'),1,NULL,'19:50:00',0,0),
 (8,(SELECT id FROM stations WHERE code='CNB'),2,'23:15:00','23:25:00',440,10),
 (8,(SELECT id FROM stations WHERE code='MAS'),3,'17:30:00','17:30:00',2176,0)
ON CONFLICT (train_id, stop_number) DO NOTHING;

INSERT INTO train_schedules(train_id, journey_date, status, delay_minutes)
SELECT t.id, d::date, 'ON_TIME', 0
FROM trains t
CROSS JOIN generate_series(CURRENT_DATE, CURRENT_DATE + INTERVAL '45 days', INTERVAL '1 day') d
ON CONFLICT (train_id, journey_date) DO NOTHING;

INSERT INTO coaches(train_id, class_code, coach_number, seat_rows, seats_per_row, position_note)
SELECT t.id, c.class_code, t.number || '-' || c.class_code || '-' || n::text, 6, 4,
       'Demonstration coach position: coach ' || n || ' of this class (not live railway data)'
FROM trains t
CROSS JOIN (VALUES ('SL'), ('3A'), ('2A')) AS c(class_code)
CROSS JOIN generate_series(1, 2) AS n
ON CONFLICT (train_id, coach_number) DO NOTHING;

INSERT INTO seats(coach_id, seat_number, seat_type)
SELECT co.id, g::text,
       CASE WHEN (g - 1) % 4 IN (0, 3) THEN 'WINDOW' ELSE 'AISLE' END
FROM coaches co
CROSS JOIN generate_series(1, 24) AS g
ON CONFLICT (coach_id, seat_number) DO NOTHING;

INSERT INTO fare_rules(train_id, class_code, base_fare_per_km, tax_percent, service_fee)
VALUES
 (NULL,'SL',0.45,5,20),
 (NULL,'3A',1.20,5,30),
 (NULL,'2A',1.80,5,40)
ON CONFLICT (train_id, class_code) DO NOTHING;

INSERT INTO cancellation_rules(hours_before_departure, refund_percent, flat_fee) VALUES
 (0, 0, 50), (4, 25, 40), (12, 50, 30), (24, 75, 20), (48, 90, 10)
ON CONFLICT (hours_before_departure) DO NOTHING;
