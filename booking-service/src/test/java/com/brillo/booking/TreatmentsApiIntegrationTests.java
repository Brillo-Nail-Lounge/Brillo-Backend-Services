package com.brillo.booking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:treatments_api;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class TreatmentsApiIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void returnsSavedTreatmentsWithInvoicesAndUpcomingBookings() throws Exception {
        String token = TestTokens.customer("usr_demo_anna");

        MvcResult result = mockMvc.perform(get("/api/treatments")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode treatments = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("treatments");

        assertTrue(treatments.size() >= 5);

        JsonNode completed = findById(treatments, "trt_002");
        assertNotNull(completed);
        assertEquals("Acrylic Extensions", completed.get("name").asText());
        assertEquals("COMPLETED", completed.get("status").asText());
        assertEquals("INV-BR-2026-0418",
                completed.get("invoice").get("invoiceNumber").asText());
        assertEquals("UPI", completed.get("invoice").get("paymentMode").asText());
        assertEquals(3, completed.get("invoice").get("lineItems").size());
        assertEquals(0.025, completed.get("invoice").get("cgstRate").asDouble(), 0.0001);
        assertEquals(1900.0,
                completed.get("invoice").get("lineItems").get(0).get("amount").asDouble(),
                0.001);

        JsonNode upcoming = findById(treatments, "bkg_demo_001");
        assertNotNull(upcoming);
        assertEquals("Scheduled via Brillo", upcoming.get("note").asText());
        assertEquals("UPCOMING", upcoming.get("status").asText());
    }

    @Test
    void requiresCustomerToken() throws Exception {
        mockMvc.perform(get("/api/treatments"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/treatments")
                        .header("Authorization", "Bearer " + TestTokens.staff()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    private static JsonNode findById(JsonNode treatments, String id) {
        for (JsonNode treatment : treatments) {
            if (id.equals(treatment.get("id").asText())) {
                return treatment;
            }
        }
        return null;
    }
}
