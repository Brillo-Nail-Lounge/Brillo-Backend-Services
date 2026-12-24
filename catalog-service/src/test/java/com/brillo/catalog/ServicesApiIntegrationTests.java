package com.brillo.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ServicesApiIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listReturnsTheCustomerAppContract() throws Exception {
        mockMvc.perform(get("/api/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services.length()").value(8))
                .andExpect(jsonPath("$.services[0].id").value("1"))
                .andExpect(jsonPath("$.services[0].name").value("Classic Manicure"))
                .andExpect(jsonPath("$.services[0].description")
                        .value("Nail shaping, cuticle care, and polish."))
                .andExpect(jsonPath("$.services[0].price").value(850.0))
                .andExpect(jsonPath("$.services[0].imageUrl")
                        .value("service_classic_manicure"))
                .andExpect(jsonPath("$.services[7].name").value("Nail Repair"));
    }

    @Test
    void detailReturnsEnvelopeAnd404() throws Exception {
        mockMvc.perform(get("/api/services/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service.id").value("2"))
                .andExpect(jsonPath("$.service.name").value("Gel Pedicure"))
                .andExpect(jsonPath("$.service.price").value(1200.0));

        mockMvc.perform(get("/api/services/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Service not found."));
    }
}
