package com.brillo.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerApiIntegrationTests {

    private static final String TEST_SECRET = "brillo-test-secret-key-0123456789abcdef";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void demoCustomerCanLoginAndReadProfileAndLoyalty() throws Exception {
        String token = login("anna@example.com", "demo1234");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value("usr_demo_anna"))
                .andExpect(jsonPath("$.user.email").value("anna@example.com"));

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.points").value(1250))
                .andExpect(jsonPath("$.user.referralCode").value("ANNA250"))
                .andExpect(jsonPath("$.user.memberSince").value("2025-01-15T10:00:00Z"));

        mockMvc.perform(get("/api/loyalty")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("Anna"))
                .andExpect(jsonPath("$.points").value(1250))
                .andExpect(jsonPath("$.tier").value("Gold"))
                .andExpect(jsonPath("$.nextTier").value("Diamond"))
                .andExpect(jsonPath("$.nextTierPoints").value(2000))
                .andExpect(jsonPath("$.pointsToNext").value(750))
                .andExpect(jsonPath("$.progress").value(0.25))
                .andExpect(jsonPath("$.nextTierBenefit").value("Diamond unlocks 15% off"))
                .andExpect(jsonPath("$.perks.length()").value(4))
                .andExpect(jsonPath("$.history.length()").value(5))
                .andExpect(jsonPath("$.history[0].label").value("New client bonus"))
                .andExpect(jsonPath("$.referralCode").value("ANNA250"));
    }

    @Test
    void registerCreatesCustomerWithWelcomeBonus() throws Exception {
        String email = "new-" + UUID.randomUUID() + "@example.com";
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "New Customer",
                "email", email,
                "password", "password123"));

        MvcResult created = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.id").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("New Customer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn();

        JsonNode response = objectMapper.readTree(created.getResponse().getContentAsString());
        String token = response.get("token").asText();

        mockMvc.perform(get("/api/loyalty")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points").value(100))
                .andExpect(jsonPath("$.tier").value("Member"))
                .andExpect(jsonPath("$.nextTier").value("Silver"))
                .andExpect(jsonPath("$.pointsToNext").value(400))
                .andExpect(jsonPath("$.history[0].label").value("Welcome bonus"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("An account with this email already exists."));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Short Password",
                                "email", "short-" + UUID.randomUUID() + "@example.com",
                                "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Password must be at least 8 characters."));
    }

    @Test
    void invalidCredentialsAndMissingTokenAreRejected() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "anna@example.com",
                                "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid email or password."));

        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void staffTokensCannotAccessCustomerEndpoints() throws Exception {
        String staffToken = Jwts.builder()
                .setSubject("stf_admin")
                .claim("email", "admin@brillo.com")
                .claim("typ", "staff")
                .setIssuedAt(new Date())
                .setExpiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(
                        Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8)),
                        SignatureAlgorithm.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/loyalty")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteAccountRemovesAccess() throws Exception {
        String email = "delete-" + UUID.randomUUID() + "@example.com";
        MvcResult created = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Delete Me",
                                "email", email,
                                "password", "password123"))))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(delete("/api/account")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token").asText();
    }
}
