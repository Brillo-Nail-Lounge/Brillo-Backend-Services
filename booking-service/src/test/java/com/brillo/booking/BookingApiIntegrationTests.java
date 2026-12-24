package com.brillo.booking;

import com.brillo.booking.client.CatalogClient;
import com.brillo.booking.client.ServiceSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.Map;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:booking_api;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class BookingApiIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CatalogClient catalogClient;

    private String token;
    private String tomorrow;

    @BeforeEach
    void setUp() {
        token = TestTokens.customer("usr_demo_anna");
        tomorrow = LocalDate.now().plusDays(1).toString();
        given(catalogClient.getService(1L)).willReturn(new ServiceSnapshot(
                1L,
                "Classic Manicure",
                "Nail shaping, cuticle care, and polish.",
                850.0,
                "Sarah Jenkins"));
    }

    @Test
    void createListUpcomingCancel() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "serviceId", "1",
                "date", tomorrow,
                "time", "6:45 PM"));

        MvcResult created = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.booking.id").isNotEmpty())
                .andExpect(jsonPath("$.booking.serviceId").value("1"))
                .andExpect(jsonPath("$.booking.serviceName").value("Classic Manicure"))
                .andExpect(jsonPath("$.booking.stylistName").value("Sarah Jenkins"))
                .andExpect(jsonPath("$.booking.date").value(tomorrow))
                .andExpect(jsonPath("$.booking.time").value("6:45 PM"))
                .andExpect(jsonPath("$.booking.status").value("UPCOMING"))
                .andReturn();

        String bookingId = objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("booking").get("id").asText();

        mockMvc.perform(get("/api/bookings")
                        .param("start", tomorrow)
                        .param("end", tomorrow)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings.length()").value(1))
                .andExpect(jsonPath("$.bookings[0].id").value(bookingId))
                .andExpect(jsonPath("$.bookings[0].serviceName").value("Classic Manicure"));

        mockMvc.perform(get("/api/bookings/upcoming")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booking.id").value(bookingId));

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("'Classic Manicure' is already booked on this day at 6:45 PM."));

        mockMvc.perform(delete("/api/bookings/" + bookingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/bookings")
                        .param("start", tomorrow)
                        .param("end", tomorrow)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings.length()").value(0));

        mockMvc.perform(get("/api/bookings/upcoming")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booking.id").value("bkg_demo_001"));
    }

    @Test
    void requiresCustomerTokenAndValidatesInput() throws Exception {
        mockMvc.perform(get("/api/bookings/upcoming"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").isNotEmpty());

        mockMvc.perform(get("/api/bookings/upcoming")
                        .header("Authorization", "Bearer " + TestTokens.staff()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "serviceId", "1",
                                "date", "not-a-date",
                                "time", "6:45 PM"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Please choose a valid date."));

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "serviceId", "1",
                                "date", tomorrow,
                                "time", "25:00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Please choose a valid time slot."));

        mockMvc.perform(get("/api/bookings")
                        .param("start", tomorrow)
                        .param("end", LocalDate.now().minusDays(1).toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("start cannot be after end."));
    }
}
