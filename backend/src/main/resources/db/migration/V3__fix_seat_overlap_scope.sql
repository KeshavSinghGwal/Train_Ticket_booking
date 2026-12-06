-- The initial exclusion constraint did not scope overlap by journey date:
-- confirming a seat on one date incorrectly blocked the same seat on every
-- other date. Recreate it with journey_date as part of the exclusion key.

ALTER TABLE seat_reservations DROP CONSTRAINT IF EXISTS seat_no_overlap;

ALTER TABLE seat_reservations
    ADD CONSTRAINT seat_no_overlap EXCLUDE USING gist (
        seat_id WITH =,
        journey_date WITH =,
        int4range(boarding_stop_no, deboarding_stop_no, '[)') WITH &&
    ) WHERE (status = 'CONFIRMED');
