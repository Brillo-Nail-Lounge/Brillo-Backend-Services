package com.brillo.auth;

import com.brillo.auth.exception.ApiException;
import com.brillo.auth.oauth.AppleTokenVerifier;
import com.brillo.auth.oauth.GoogleTokenVerifier;
import com.brillo.auth.oauth.SocialIdentity;
import com.brillo.auth.repository.OAuthAccountRepository;
import com.brillo.auth.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SocialAuthIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OAuthAccountRepository oauthAccountRepository;

    @Autowired
    private UserRepository userRepository;

    @MockBean
    private GoogleTokenVerifier googleTokenVerifier;

    @MockBean
    private AppleTokenVerifier appleTokenVerifier;

    @BeforeEach
    void setUp() {
        when(googleTokenVerifier.provider()).thenReturn(GoogleTokenVerifier.PROVIDER);
        when(appleTokenVerifier.provider()).thenReturn(AppleTokenVerifier.PROVIDER);
    }

    @Test
    void googleCreatesAndReusesCustomerAccount() throws Exception {
        String email = "google-" + UUID.randomUUID() + "@example.com";
        String subject = "google-sub-" + UUID.randomUUID();
        when(googleTokenVerifier.verify("google-id-token", null))
                .thenReturn(new SocialIdentity(subject, email, true, "Google Customer"));

        MvcResult created = mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "google-id-token"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.user.id", notNullValue()))
                .andExpect(jsonPath("$.user.name").value("Google Customer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn();

        JsonNode first = objectMapper.readTree(created.getResponse().getContentAsString());
        String token = first.get("token").asText();
        String userId = first.get("user").get("id").asText();

        mockMvc.perform(get("/api/loyalty")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points").value(100))
                .andExpect(jsonPath("$.history[0].label").value("Welcome bonus"));

        MvcResult again = mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "google-id-token"))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode second = objectMapper.readTree(again.getResponse().getContentAsString());
        assertEquals(userId, second.get("user").get("id").asText());
        assertEquals(1, userRepository.findAll().stream()
                .filter(user -> user.getEmail().equals(email))
                .count());
    }

    @Test
    void googleLinksVerifiedEmailToExistingPasswordAccount() throws Exception {
        when(googleTokenVerifier.verify("existing-google-token", null))
                .thenReturn(new SocialIdentity(
                        "google-sub-existing",
                        "anna@example.com",
                        true,
                        "Anna From Google"));

        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "existing-google-token"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value("usr_demo_anna"))
                .andExpect(jsonPath("$.user.name").value("Anna"));

        assertEquals(1, userRepository.findAll().stream()
                .filter(user -> user.getEmail().equals("anna@example.com"))
                .count());
    }

    @Test
    void appleCreatesCustomerAndReusesSubjectWithoutEmailOnLaterLogin() throws Exception {
        String relayEmail = "apple-" + UUID.randomUUID() + "@privaterelay.appleid.com";
        String subject = "apple-sub-" + UUID.randomUUID();
        when(appleTokenVerifier.verify("apple-id-token", "raw-nonce"))
                .thenReturn(new SocialIdentity(subject, relayEmail, true, null));

        MvcResult created = mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "apple-id-token",
                                "nonce", "raw-nonce",
                                "name", "Apple Customer"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Apple Customer"))
                .andExpect(jsonPath("$.user.email").value(relayEmail))
                .andReturn();

        String userId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("user").get("id").asText();

        when(appleTokenVerifier.verify("apple-id-token-2", null))
                .thenReturn(new SocialIdentity(subject, null, false, null));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "apple-id-token-2"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id", is(userId)))
                .andExpect(jsonPath("$.user.email").value(relayEmail));
    }

    @Test
    void socialLoginRejectsInvalidTokensUnverifiedEmailsAndMissingEmail() throws Exception {
        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("idToken", ""))))
                .andExpect(status().isBadRequest());

        when(googleTokenVerifier.verify("bad-token", null))
                .thenThrow(new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "Google sign-in could not be verified. Please try again."));

        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("idToken", "bad-token"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "Google sign-in could not be verified. Please try again."));

        when(googleTokenVerifier.verify("unverified-token", null))
                .thenReturn(new SocialIdentity(
                        "google-sub-unverified",
                        "unverified@example.com",
                        false,
                        "Unverified"));

        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "unverified-token"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "Your Google email address isn't verified."));

        when(appleTokenVerifier.verify("no-email-token", null))
                .thenReturn(new SocialIdentity("apple-sub-no-email", null, true, null));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "no-email-token"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "We couldn't get an email address from your Apple account."));

        mockMvc.perform(post("/api/auth/oauth/unknown")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("idToken", "token"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Unsupported sign-in provider."));
    }

    @Test
    void appleWebCallbackCreatesSingleUseHandoffThatLogsIn() throws Exception {
        String email = "apple-web-" + UUID.randomUUID() + "@example.com";
        when(appleTokenVerifier.verify("apple-web-id-token", "raw-web-nonce"))
                .thenReturn(new SocialIdentity(
                        "apple-web-sub-" + UUID.randomUUID(),
                        email,
                        true,
                        null));

        MvcResult callback = mockMvc.perform(post("/api/auth/oauth/apple/callback")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("state", "state-123")
                        .param("id_token", "apple-web-id-token")
                        .param("user", "{\"name\":{\"firstName\":\"Web\",\"lastName\":\"Customer\"}}"))
                .andExpect(status().isSeeOther())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", startsWith(
                                "com.naillounge.brillocolor://oauth/apple/callback?")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", containsString("state=state-123")))
                .andReturn();

        String location = callback.getResponse().getHeader("Location");
        URI uri = URI.create(location);
        var query = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        String handoffCode = query.getFirst("code");
        assertNotNull(handoffCode);
        assertTrue(handoffCode.startsWith("handoff_"));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", handoffCode,
                                "nonce", "raw-web-nonce"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Web Customer"))
                .andExpect(jsonPath("$.user.email").value(email));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", handoffCode,
                                "nonce", "raw-web-nonce"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "Apple sign-in expired. Please try again."));
    }

    @Test
    void appleHandoffStaysConsumedWhenVerificationFails() throws Exception {
        when(appleTokenVerifier.verify("unverifiable-apple-token", "raw-nonce"))
                .thenThrow(new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "Apple sign-in could not be verified. Please try again."));

        MvcResult callback = mockMvc.perform(post("/api/auth/oauth/apple/callback")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("id_token", "unverifiable-apple-token"))
                .andExpect(status().isSeeOther())
                .andReturn();

        String location = callback.getResponse().getHeader("Location");
        String handoffCode = UriComponentsBuilder.fromUri(URI.create(location))
                .build()
                .getQueryParams()
                .getFirst("code");
        assertNotNull(handoffCode);

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", handoffCode,
                                "nonce", "raw-nonce"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "Apple sign-in could not be verified. Please try again."));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", handoffCode,
                                "nonce", "raw-nonce"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(
                        "Apple sign-in expired. Please try again."));
    }

    @Test
    void appleWebCallbackRedirectsErrorsAndHandoffRequiresNonce() throws Exception {
        mockMvc.perform(post("/api/auth/oauth/apple/callback")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("state", "state-cancel")
                        .param("error", "user_cancelled_authorize"))
                .andExpect(status().isSeeOther())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", containsString("error=user_cancelled_authorize")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", containsString("state=state-cancel")));

        mockMvc.perform(post("/api/auth/oauth/apple/callback")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("state", "state-missing"))
                .andExpect(status().isSeeOther())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", containsString("error=invalid_request")));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", "handoff_missing",
                                "nonce", "raw-web-nonce"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "handoffCode", "handoff_any"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Missing sign-in nonce."));
    }

    @Test
    void deletingSocialAccountRemovesLinkedOAuthAccount() throws Exception {
        String email = "delete-social-" + UUID.randomUUID() + "@example.com";
        String subject = "google-sub-delete-" + UUID.randomUUID();
        when(googleTokenVerifier.verify("delete-google-token", null))
                .thenReturn(new SocialIdentity(subject, email, true, "Delete Social"));

        MvcResult created = mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "idToken", "delete-google-token"))))
                .andExpect(status().isOk())
                .andReturn();

        String token = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("token").asText();
        assertTrue(oauthAccountRepository.findByProviderAndSubject("google", subject).isPresent());

        mockMvc.perform(delete("/api/account")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertTrue(oauthAccountRepository.findByProviderAndSubject("google", subject).isEmpty());
    }
}
