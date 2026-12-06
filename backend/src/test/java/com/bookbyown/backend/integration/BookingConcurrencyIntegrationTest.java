package com.bookbyown.backend.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real PostgreSQL integration test. It is skipped automatically when no Docker
 * daemon is available; on a developer machine with Docker it exercises the
 * complete booking -> payment -> seat-confirmation workflow under concurrency.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BookingConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("bookbyown")
            .withUsername("bookbyown")
            .withPassword("password");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("app.firebase-enabled", () -> "false");
        registry.add("jwt.secret", () -> "integration-test-secret-at-least-32-characters-long");
    }

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate rest;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void concurrentHoldsAndConfirmationsNeverDoubleBookASeat() throws Exception {
        String token = login("user@bookbyown.com", "User@1234");
        String date = LocalDate.now().plusDays(1).toString();
        JsonNode trains = rest.getForObject(
                "http://localhost:" + port + "/api/trains/search?from=NDLS&to=JP&date=" + date,
                JsonNode.class);
        assertNotNull(trains);
        JsonNode content = trains.path("content");
        assertTrue(content.isArray() && content.size() > 0);

        long trainId = -1;
        for (JsonNode train : content) {
            for (JsonNode clazz : train.path("classes")) {
                if (clazz.path("availableSeats").asInt() > 0) {
                    trainId = train.path("trainId").asLong();
                    break;
                }
            }
            if (trainId > 0) break;
        }
        assertTrue(trainId > 0, "A train with available seats is required");

        final long selectedTrainId = trainId;
        // 1) Concurrent hold creation: every booking must get a distinct seat.
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<JsonNode>> futures = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            final int index = i;
            futures.add(pool.submit(() -> createBooking(token, selectedTrainId, date, "Concurrent Passenger " + index)));
        }
        Set<String> seats = new HashSet<>();
        List<String> pnrs = new ArrayList<>();
        for (Future<JsonNode> future : futures) {
            JsonNode booking = future.get(30, TimeUnit.SECONDS);
            assertNotNull(booking, "Booking creation failed");
            pnrs.add(booking.path("pnr").asText());
            seats.add(booking.path("passengers").get(0).path("seatNumber").asText());
        }
        assertEquals(6, seats.size(), "Two concurrent holds allocated the same seat");

        // 2) Concurrent confirmations of one payment: exactly one must win.
        JsonNode firstBooking = rest.exchange(
                "http://localhost:" + port + "/api/bookings/" + bookingId(token, pnrs.get(0)),
                HttpMethod.GET, authEntity(token, null), JsonNode.class).getBody();
        assertNotNull(firstBooking);
        JsonNode order = rest.exchange(
                "http://localhost:" + port + "/api/payments/orders/" + firstBooking.path("id").asLong(),
                HttpMethod.POST, authEntity(token, null), JsonNode.class).getBody();
        assertNotNull(order);
        String orderId = order.path("orderId").asText();

        List<Future<Integer>> verifies = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            verifies.add(pool.submit(() -> verifyPayment(token, orderId, firstBooking.path("id").asLong())));
        }
        int successes = 0;
        for (Future<Integer> f : verifies) {
            if (f.get(30, TimeUnit.SECONDS) == 200) successes++;
        }
        pool.shutdown();
        assertTrue(successes >= 1, "At least one payment verification must succeed");
        assertEquals(1, successes, "Payment was confirmed more than once");

        JsonNode confirmed = rest.exchange(
                "http://localhost:" + port + "/api/bookings/pnr/" + pnrs.get(0),
                HttpMethod.GET, authEntity(token, null), JsonNode.class).getBody();
        assertNotNull(confirmed);
        assertEquals("CONFIRMED", confirmed.path("status").asText());
    }

    private String login(String identifier, String password) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("identifier", identifier);
        body.put("password", password);
        ResponseEntity<JsonNode> response = rest.exchange(
                "http://localhost:" + port + "/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(body.toString(), jsonHeaders()), JsonNode.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return response.getBody().path("accessToken").asText();
    }

    private JsonNode createBooking(String token, long trainId, String date, String name) throws Exception {
        ObjectNode passenger = mapper.createObjectNode();
        passenger.put("name", name);
        passenger.put("age", 30);
        passenger.put("gender", "MALE");
        passenger.put("seatPreference", "NO_PREFERENCE");
        ArrayNode passengers = mapper.createArrayNode();
        passengers.add(passenger);
        ObjectNode body = mapper.createObjectNode();
        body.put("trainId", trainId);
        body.put("journeyDate", date);
        body.put("fromStationCode", "NDLS");
        body.put("toStationCode", "JP");
        body.put("classCode", "3A");
        body.set("passengers", passengers);
        body.put("seatPreference", "NO_PREFERENCE");
        ResponseEntity<JsonNode> response = rest.exchange(
                "http://localhost:" + port + "/api/bookings", HttpMethod.POST,
                authEntity(token, body.toString()), JsonNode.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        return response.getBody();
    }

    private int verifyPayment(String token, String orderId, long bookingId) {
        ObjectNode body = mapper.createObjectNode();
        body.put("bookingId", bookingId);
        body.put("razorpayOrderId", orderId);
        body.put("razorpayPaymentId", "pay_demo_concurrent");
        body.put("signature", "demo_pay_demo_concurrent");
        ResponseEntity<JsonNode> response = rest.exchange(
                "http://localhost:" + port + "/api/payments/verify", HttpMethod.POST,
                authEntity(token, body.toString()), JsonNode.class);
        return response.getStatusCode().value();
    }

    private long bookingId(String token, String pnr) {
        JsonNode booking = rest.exchange(
                "http://localhost:" + port + "/api/bookings/pnr/" + pnr,
                HttpMethod.GET, authEntity(token, null), JsonNode.class).getBody();
        return booking == null ? 0 : booking.path("id").asLong();
    }

    private HttpEntity<String> authEntity(String token, String body) {
        HttpHeaders headers = jsonHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
