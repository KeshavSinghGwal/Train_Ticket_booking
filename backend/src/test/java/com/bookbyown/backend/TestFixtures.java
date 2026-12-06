package com.bookbyown.backend;

import com.bookbyown.backend.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TestFixtures {
    private TestFixtures() {}

    public static Station station(long id, String code) {
        Station s = new Station();
        s.setId(id);
        s.setCode(code);
        s.setName(code + " Junction");
        s.setCity(code);
        return s;
    }

    public static Train train(long id, String number) {
        Train t = new Train();
        t.setId(id);
        t.setNumber(number);
        t.setName("Demo " + number);
        t.setActive(true);
        return t;
    }

    public static Coach coach(long id, Train train, String classCode, String number) {
        Coach c = new Coach();
        c.setId(id);
        c.setTrain(train);
        c.setClassCode(classCode);
        c.setCoachNumber(number);
        return c;
    }

    public static Seat seat(long id, Coach coach, String number, SeatType type) {
        Seat s = new Seat();
        s.setId(id);
        s.setCoach(coach);
        s.setSeatNumber(number);
        s.setSeatType(type);
        s.setActive(true);
        return s;
    }

    public static User user(long id) {
        User u = new User();
        u.setId(id);
        u.setEmail("user" + id + "@test.com");
        u.setFullName("Test User");
        u.setPasswordHash("hash");
        u.setVerified(true);
        return u;
    }

    public static Booking booking(long id, Train train, User user, String pnr) {
        Booking b = new Booking();
        b.setId(id);
        b.setPnr(pnr);
        b.setTrain(train);
        b.setUser(user);
        b.setFromStation(station(1L, "NDLS"));
        b.setToStation(station(2L, "JP"));
        b.setJourneyDate(LocalDate.now().plusDays(2));
        b.setTravelClass("3A");
        b.setBaseAmount(BigDecimal.valueOf(400));
        b.setTaxAmount(BigDecimal.valueOf(20));
        b.setFeeAmount(BigDecimal.valueOf(30));
        b.setTotalAmount(BigDecimal.valueOf(450));
        b.setStatus(BookingStatus.CONFIRMED);
        return b;
    }

    public static FareRule fareRule(String classCode, String perKm, String fee) {
        FareRule rule = new FareRule();
        rule.setClassCode(classCode);
        rule.setBaseFarePerKm(new BigDecimal(perKm));
        rule.setTaxPercent(new BigDecimal("5"));
        rule.setServiceFee(new BigDecimal(fee));
        return rule;
    }
}
