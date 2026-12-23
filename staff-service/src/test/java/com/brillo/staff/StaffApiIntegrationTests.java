package com.brillo.staff;

import com.brillo.staff.entity.Booking;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.repository.BookingRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StaffApiIntegrationTests {

    private static final String TEST_JWT_SECRET = "brillo-test-secret-key-0123456789abcdef";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private StaffAccountRepository staffAccountRepository;

    @LocalServerPort
    private int port;

    private String ownerToken;
    private String managerToken;
    private String frontDeskToken;
    private String stylistToken;
    private String customerToken;
    private String today;

    private record ApiResult(int status, JsonNode data) {
    }

    @BeforeAll
    void setUp() throws Exception {
        today = LocalDate.now().toString();

        ownerToken = staffLogin("admin@brillo.com", "admin1234");
        managerToken = staffLogin("manager@brillo.com", "brillo1234");
        frontDeskToken = staffLogin("frontdesk@brillo.com", "brillo1234");
        stylistToken = staffLogin("stylist@brillo.com", "brillo1234");
        customerToken = createCustomerToken();
    }

    private String staffLogin(String email, String password) throws Exception {
        ApiResult result = api(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/staff/auth/login"),
                null, Map.of("email", email, "password", password));
        assertEquals(200, result.status(), "staff login failed: " + result.data());
        return result.data().path("accessToken").asText();
    }

    private String createCustomerToken() {
        byte[] keyBytes = TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8);
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject("usr_demo_anna")
                .claim("email", "anna@example.com")
                .claim("name", "Anna")
                .claim("typ", "customer")
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(keyBytes), SignatureAlgorithm.HS256)
                .compact();
    }

    private ApiResult get(String path, String token) throws Exception {
        return api(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path), token, null);
    }

    private ApiResult post(String path, String token, Object body) throws Exception {
        return api(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path), token, body);
    }

    private ApiResult patch(String path, String token, Object body) throws Exception {
        return api(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(path), token, body);
    }

    private ApiResult put(String path, String token, Object body) throws Exception {
        return api(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path), token, body);
    }

    private ApiResult delete(String path, String token) throws Exception {
        return api(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(path), token, null);
    }

    private ApiResult api(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = text == null || text.isBlank() ? null : objectMapper.readTree(text);
        return new ApiResult(result.getResponse().getStatus(), data);
    }

    private String createBooking(String time, String price, String status, String staffStatus) {
        String id = "bkg_" + UUID.randomUUID();
        bookingRepository.saveAndFlush(Booking.builder()
                .id(id)
                .customerId("usr_demo_anna")
                .customerName("Anna")
                .customerEmail("anna@example.com")
                .serviceId(1L)
                .serviceName("Classic Manicure")
                .serviceDescription("Nail shaping, cuticle care, and polish.")
                .stylistName("Sarah Jenkins")
                .priceAmount(new BigDecimal(price))
                .date(today)
                .time(time)
                .status(status)
                .staffStatus(staffStatus)
                .createdAt(Instant.now())
                .build());
        return id;
    }

    private static void assertMoney(JsonNode node, String expected) {
        assertFalse(node == null || node.isMissingNode() || node.isNull(), "missing money value");
        assertEquals(0, node.decimalValue().compareTo(new BigDecimal(expected)),
                "expected " + expected + " but was " + node);
    }

    // ── Token isolation & authentication ────────────────────────────────────

    @Test
    @Order(1)
    void staffAndCustomerTokensAreNotInterchangeable() throws Exception {
        ApiResult unauthenticated = get("/api/staff/me", null);
        assertEquals(401, unauthenticated.status());

        ApiResult customerMe = get("/api/staff/me", customerToken);
        assertEquals(401, customerMe.status());

        ApiResult invalidToken = get("/api/staff/me", "not-a-jwt");
        assertEquals(401, invalidToken.status());
    }

    @Test
    @Order(2)
    void staffPasswordLoginReturnsRoleAndPermissions() throws Exception {
        ApiResult me = get("/api/staff/me", ownerToken);
        assertEquals(200, me.status());
        assertEquals("OWNER", me.data().path("staff").path("role").asText());
        assertTrue(me.data().path("permissions").toString().contains("audit:read"));

        ApiResult badLogin = post("/api/staff/auth/login", null,
                Map.of("email", "admin@brillo.com", "password", "wrong-password"));
        assertEquals(401, badLogin.status());
        assertTrue(badLogin.data().path("remainingAttempts").asInt() >= 0);
    }

    // ── Device enrollment, PIN unlock, refresh rotation & revocation ────────

    @Test
    @Order(3)
    void deviceEnrollmentPinUnlockRefreshRotationAndRevocation() throws Exception {
        // Front desk cannot enroll devices.
        ApiResult forbidden = post("/api/staff/devices/enroll", frontDeskToken,
                Map.of("name", "Lobby Tablet", "type", "ANDROID_TABLET"));
        assertEquals(403, forbidden.status());

        ApiResult enrolled = post("/api/staff/devices/enroll", ownerToken,
                Map.of("name", "Lobby Tablet", "type", "ANDROID_TABLET"));
        assertEquals(201, enrolled.status());
        String enrollmentToken = enrolled.data().path("enrollmentToken").asText();
        String deviceId = enrolled.data().path("device").path("id").asText();
        assertFalse(enrollmentToken.isBlank());

        ApiResult badActivation = post("/api/staff/devices/activate", null,
                Map.of("enrollmentToken", "not-a-real-token"));
        assertEquals(400, badActivation.status());

        ApiResult activated = post("/api/staff/devices/activate", null,
                Map.of("enrollmentToken", enrollmentToken));
        assertEquals(200, activated.status());
        String deviceSecret = activated.data().path("deviceSecret").asText();
        assertFalse(deviceSecret.isBlank());

        ApiResult deviceStaff = post("/api/staff/devices/" + deviceId + "/staff", null,
                Map.of("deviceSecret", deviceSecret));
        assertEquals(200, deviceStaff.status());
        boolean adminListed = false;
        for (JsonNode member : deviceStaff.data().path("staff")) {
            if ("stf_admin".equals(member.path("id").asText()) && member.path("hasPin").asBoolean()) {
                adminListed = true;
            }
        }
        assertTrue(adminListed);

        ApiResult pinLogin = post("/api/staff/login", null, Map.of(
                "deviceId", deviceId,
                "deviceSecret", deviceSecret,
                "staffId", "stf_admin",
                "pin", "1234"));
        assertEquals(200, pinLogin.status(), "pin login failed: " + pinLogin.data());
        String pinAccessToken = pinLogin.data().path("accessToken").asText();
        String pinRefreshToken = pinLogin.data().path("refreshToken").asText();
        assertFalse(pinAccessToken.isBlank());
        assertFalse(pinRefreshToken.isBlank());

        ApiResult pinMe = get("/api/staff/me", pinAccessToken);
        assertEquals(200, pinMe.status());
        assertEquals(deviceId, pinMe.data().path("deviceId").asText());

        ApiResult refreshed = post("/api/staff/refresh", null,
                Map.of("refreshToken", pinRefreshToken));
        assertEquals(200, refreshed.status());
        String rotatedRefreshToken = refreshed.data().path("refreshToken").asText();
        assertNotEquals(pinRefreshToken, rotatedRefreshToken);

        ApiResult rotatedMe = get("/api/staff/me", refreshed.data().path("accessToken").asText());
        assertEquals(200, rotatedMe.status());

        // Replaying a rotated refresh token is rejected and revokes the family.
        ApiResult replay = post("/api/staff/refresh", null,
                Map.of("refreshToken", pinRefreshToken));
        assertEquals(401, replay.status());

        // Re-login after the reuse detection revoked the owner's sessions.
        ownerToken = staffLogin("admin@brillo.com", "admin1234");

        ApiResult revoked = post("/api/staff/revoke", ownerToken, null);
        assertEquals(200, revoked.status());

        ApiResult afterRevoke = get("/api/staff/me", ownerToken);
        assertEquals(401, afterRevoke.status());

        ownerToken = staffLogin("admin@brillo.com", "admin1234");

        // Revoking the device invalidates its credential.
        ApiResult deviceRevoked = post("/api/staff/devices/" + deviceId + "/revoke", ownerToken, null);
        assertEquals(200, deviceRevoked.status());

        ApiResult afterDeviceRevoke = post("/api/staff/login", null, Map.of(
                "deviceId", deviceId,
                "deviceSecret", deviceSecret,
                "staffId", "stf_admin",
                "pin", "1234"));
        assertEquals(401, afterDeviceRevoke.status());
    }

    @Test
    @Order(4)
    void pinLockoutKicksInAfterRepeatedFailures() throws Exception {
        ApiResult enrolled = post("/api/staff/devices/enroll", ownerToken,
                Map.of("name", "Stylist Tablet", "type", "IPAD"));
        assertEquals(201, enrolled.status());
        String deviceId = enrolled.data().path("device").path("id").asText();

        ApiResult activated = post("/api/staff/devices/activate", null,
                Map.of("enrollmentToken", enrolled.data().path("enrollmentToken").asText()));
        String deviceSecret = activated.data().path("deviceSecret").asText();

        int lastStatus = 0;
        for (int attempt = 0; attempt < 5; attempt++) {
            ApiResult failed = post("/api/staff/login", null, Map.of(
                    "deviceId", deviceId,
                    "deviceSecret", deviceSecret,
                    "staffId", "stf_stylist",
                    "pin", "0000"));
            lastStatus = failed.status();
        }
        assertEquals(423, lastStatus);

        ApiResult locked = post("/api/staff/login", null, Map.of(
                "deviceId", deviceId,
                "deviceSecret", deviceSecret,
                "staffId", "stf_stylist",
                "pin", "1234"));
        assertEquals(423, locked.status());
        assertTrue(locked.data().path("retryAfterSeconds").asLong() > 0);

        StaffAccount stylist = staffAccountRepository.findById("stf_stylist").orElseThrow();
        stylist.setFailedLoginAttempts(0);
        stylist.setLockedUntil(null);
        staffAccountRepository.saveAndFlush(stylist);

        ApiResult unlocked = post("/api/staff/login", null, Map.of(
                "deviceId", deviceId,
                "deviceSecret", deviceSecret,
                "staffId", "stf_stylist",
                "pin", "1234"));
        assertEquals(200, unlocked.status());
    }

    @Test
    @Order(5)
    void rolePermissionsAreEnforcedOnStaffEndpoints() throws Exception {
        assertEquals(403, get("/api/staff/audit", frontDeskToken).status());
        assertEquals(403, get("/api/staff/devices", stylistToken).status());
        assertEquals(403, get("/api/staff/audit", stylistToken).status());
        assertEquals(403, get("/api/staff/accounts", frontDeskToken).status());
        ApiResult directory = get("/api/staff/directory", frontDeskToken);
        assertEquals(200, directory.status());
        assertTrue(directory.data().path("staff").isArray());
        assertEquals(200, get("/api/staff/directory", stylistToken).status());
        assertEquals(200, get("/api/staff/audit", managerToken).status());
        assertEquals(200, get("/api/staff/audit", ownerToken).status());

        ApiResult managerOwner = post("/api/staff/accounts", managerToken, Map.of(
                "name", "Sneaky Owner",
                "email", "sneaky@brillo.com",
                "password", "password123",
                "role", "OWNER"));
        assertEquals(403, managerOwner.status());

        ApiResult created = post("/api/staff/accounts", ownerToken, Map.of(
                "name", "New Stylist",
                "email", "new.stylist@brillo.com",
                "password", "password123",
                "role", "STYLIST",
                "pin", "5678"));
        assertEquals(201, created.status());
        assertEquals("STYLIST", created.data().path("staff").path("role").asText());

        ApiResult duplicate = post("/api/staff/accounts", ownerToken, Map.of(
                "name", "Duplicate Stylist",
                "email", "new.stylist@brillo.com",
                "password", "password123",
                "role", "STYLIST"));
        assertEquals(409, duplicate.status());
    }

    // ── Queue workflow ──────────────────────────────────────────────────────

    @Test
    @Order(6)
    void queueWorkflowEnforcesTransitionsAndWritesAuditEntries() throws Exception {
        String bookingId = createBooking("6:45 PM", "850.00", "UPCOMING", "UPCOMING");

        ApiResult queue = get("/api/staff/queue?date=" + today, frontDeskToken);
        assertEquals(200, queue.status());
        boolean listed = false;
        for (JsonNode booking : queue.data().path("bookings")) {
            if (bookingId.equals(booking.path("id").asText())) {
                listed = true;
            }
        }
        assertTrue(listed);

        ApiResult checkedIn = patch("/api/staff/queue/" + bookingId + "/status", frontDeskToken,
                Map.of("status", "CHECKED_IN"));
        assertEquals(200, checkedIn.status());
        assertEquals("CHECKED_IN", checkedIn.data().path("booking").path("status").asText());
        assertEquals("UPCOMING", checkedIn.data().path("booking").path("customerStatus").asText());
        assertFalse(checkedIn.data().path("booking").path("checkedInAt").isNull());

        ApiResult inService = patch("/api/staff/queue/" + bookingId + "/status", frontDeskToken,
                Map.of("status", "IN_SERVICE"));
        assertEquals(200, inService.status());

        // Customer-visible status stays UPCOMING while the staff workflow advances.
        Booking stored = bookingRepository.findById(bookingId).orElseThrow();
        assertEquals("UPCOMING", stored.getStatus());
        assertEquals("IN_SERVICE", stored.getStaffStatus());

        ApiResult invalid = patch("/api/staff/queue/" + bookingId + "/status", frontDeskToken,
                Map.of("status", "CHECKED_IN"));
        assertEquals(409, invalid.status());

        ApiResult assigned = patch("/api/staff/queue/" + bookingId + "/assign", frontDeskToken,
                Map.of("staffId", "stf_stylist"));
        assertEquals(200, assigned.status());

        ApiResult completed = patch("/api/staff/queue/" + bookingId + "/status", stylistToken,
                Map.of("status", "COMPLETED"));
        assertEquals(200, completed.status());
        assertEquals("COMPLETED", completed.data().path("booking").path("status").asText());
        assertEquals("COMPLETED", completed.data().path("booking").path("customerStatus").asText());

        Booking completedStored = bookingRepository.findById(bookingId).orElseThrow();
        assertEquals("COMPLETED", completedStored.getStatus());
        assertEquals("COMPLETED", completedStored.getStaffStatus());

        ApiResult audit = get("/api/staff/audit?entityId=" + bookingId, managerToken);
        assertEquals(200, audit.status());
        List<JsonNode> statusEvents = new ArrayList<>();
        for (JsonNode entry : audit.data().path("entries")) {
            if ("booking.status_changed".equals(entry.path("action").asText())) {
                statusEvents.add(entry);
            }
        }
        assertEquals(3, statusEvents.size());
        for (JsonNode event : statusEvents) {
            assertFalse(event.path("staffId").asText().isBlank());
            assertFalse(event.path("details").path("from").asText().isBlank());
            assertFalse(event.path("details").path("to").asText().isBlank());
        }

        // Stylists can only update bookings assigned to them.
        String unassignedId = createBooking("9:00 PM", "850.00", "UPCOMING", "UPCOMING");
        ApiResult stylistUnassigned = patch("/api/staff/queue/" + unassignedId + "/status",
                stylistToken, Map.of("status", "CHECKED_IN"));
        assertEquals(403, stylistUnassigned.status());
    }

    // ── Manual payments, discounts & refunds ────────────────────────────────

    @Test
    @Order(7)
    void manualPaymentsDiscountsAndRefundsAreAuditedAndRoleGated() throws Exception {
        String bookingId = createBooking("7:30 PM", "850.00", "UPCOMING", "UPCOMING");

        ApiResult payment = post("/api/staff/queue/" + bookingId + "/payments", frontDeskToken,
                Map.of("amount", 500, "mode", "CASH"));
        assertEquals(201, payment.status(), "payment failed: " + payment.data());
        assertMoney(payment.data().path("booking").path("balance"), "350");
        String paymentId = payment.data().path("payment").path("id").asText();

        ApiResult overpay = post("/api/staff/queue/" + bookingId + "/payments", frontDeskToken,
                Map.of("amount", 400, "mode", "CARD"));
        assertEquals(409, overpay.status());
        assertMoney(overpay.data().path("balance"), "350");

        ApiResult frontDeskDiscount = post("/api/staff/queue/" + bookingId + "/discounts",
                frontDeskToken, Map.of("amount", 100, "reason", "Loyalty"));
        assertEquals(403, frontDeskDiscount.status());

        ApiResult discount = post("/api/staff/queue/" + bookingId + "/discounts", managerToken,
                Map.of("amount", 100, "reason", "Loyalty"));
        assertEquals(201, discount.status());

        ApiResult missingReason = post("/api/staff/queue/" + bookingId + "/discounts",
                managerToken, Map.of("amount", 10));
        assertEquals(400, missingReason.status());

        ApiResult remaining = post("/api/staff/queue/" + bookingId + "/payments", frontDeskToken,
                Map.of("amount", 250, "mode", "UPI", "reference", "UPI-123"));
        assertEquals(201, remaining.status());
        assertMoney(remaining.data().path("booking").path("balance"), "0");

        ApiResult frontDeskRefund = post("/api/staff/payments/" + paymentId + "/refunds",
                frontDeskToken, Map.of("amount", 100, "reason", "Goodwill"));
        assertEquals(403, frontDeskRefund.status());

        ApiResult refund = post("/api/staff/payments/" + paymentId + "/refunds", managerToken,
                Map.of("amount", 100, "reason", "Goodwill"));
        assertEquals(201, refund.status());
        assertEquals("PARTIALLY_REFUNDED", refund.data().path("payment").path("status").asText());

        ApiResult tooMuch = post("/api/staff/payments/" + paymentId + "/refunds", managerToken,
                Map.of("amount", 450, "reason", "Too much"));
        assertEquals(400, tooMuch.status());
        assertMoney(tooMuch.data().path("refundable"), "400");

        ApiResult audit = get("/api/staff/audit?entityId=" + bookingId, managerToken);
        assertEquals(200, audit.status());

        ApiResult paymentAudit = get("/api/staff/audit?action=payment.recorded&limit=10", managerToken);
        assertEquals(200, paymentAudit.status());
        assertTrue(hasEntry(paymentAudit, "details", "bookingId", bookingId));

        ApiResult discountAudit = get("/api/staff/audit?action=discount.applied&limit=10", managerToken);
        assertTrue(hasEntry(discountAudit, "entityId", null, bookingId));

        ApiResult refundAudit = get("/api/staff/audit?action=refund.created&limit=10", managerToken);
        assertTrue(hasEntry(refundAudit, "details", "bookingId", bookingId));

        ApiResult detail = get("/api/staff/queue/" + bookingId, frontDeskToken);
        assertEquals(200, detail.status());
        assertMoney(detail.data().path("booking").path("balance"), "0");
        assertEquals(2, detail.data().path("payments").size());
        assertEquals(1, detail.data().path("discounts").size());

        ApiResult payments = get("/api/staff/queue/" + bookingId + "/payments", frontDeskToken);
        assertEquals(200, payments.status());
        assertEquals(2, payments.data().path("payments").size());

        ApiResult refunds = get("/api/staff/payments/" + paymentId + "/refunds", frontDeskToken);
        assertEquals(200, refunds.status());
        assertEquals(1, refunds.data().path("refunds").size());
    }

    private static boolean hasEntry(ApiResult result, String field, String nestedField, String expected) {
        for (JsonNode entry : result.data().path("entries")) {
            JsonNode node = entry.path(field);
            if (nestedField != null) {
                node = node.path(nestedField);
            }
            if (expected.equals(node.asText())) {
                return true;
            }
        }
        return false;
    }

    // ── Realtime SSE ────────────────────────────────────────────────────────

    @Test
    @Order(8)
    void realtimeSseEndpointRequiresStaffToken() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/api/staff/events"))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode());
    }

    @Test
    @Order(9)
    void realtimeSseStreamDeliversDeviceAndQueueEvents() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        String url = baseUrl() + "/api/staff/events?access_token="
                + URLEncoder.encode(ownerToken, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "text/event-stream")
                .GET()
                .build();
        HttpResponse<InputStream> response = client.send(
                request, HttpResponse.BodyHandlers.ofInputStream());
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("content-type").orElse("")
                .startsWith("text/event-stream"));

        StringBuffer buffer = new StringBuffer();
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    synchronized (buffer) {
                        buffer.append(line).append('\n');
                    }
                }
            } catch (IOException ignored) {
                // Stream closed at the end of the test.
            }
        });
        reader.setDaemon(true);
        reader.start();

        try {
            readUntil(buffer, "event:connected");

            ApiResult enrolled = post("/api/staff/devices/enroll", ownerToken,
                    Map.of("name", "SSE Tablet", "type", "WEB"));
            assertEquals(201, enrolled.status());
            readUntil(buffer, "event:device.enrolled");

            String bookingId = createBooking("8:15 PM", "500.00", "UPCOMING", "UPCOMING");
            ApiResult checkedIn = patch("/api/staff/queue/" + bookingId + "/status", frontDeskToken,
                    Map.of("status", "CHECKED_IN"));
            assertEquals(200, checkedIn.status());
            readUntil(buffer, "event:queue.updated");
        } finally {
            try {
                response.body().close();
            } catch (IOException ignored) {
                // Already closed.
            }
        }
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    private static void readUntil(StringBuffer buffer, String needle) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            String current;
            synchronized (buffer) {
                current = buffer.toString().replace("event: ", "event:");
            }
            if (current.contains(needle)) {
                return;
            }
            Thread.sleep(25);
        }
        String current;
        synchronized (buffer) {
            current = buffer.toString();
        }
        fail("Timed out waiting for \"" + needle + "\". Received: " + current);
    }
}
