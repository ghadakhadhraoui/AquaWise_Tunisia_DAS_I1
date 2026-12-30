package tn.aquawise.waterdemand.integration;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The security rules of MS4 with the real filter chain and signed tokens shaped like Keycloak tokens:
 * public paths → 200; no token or bad token → 401; valid token without "farmer" → 403; farmer → 200.
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@ActiveProfiles("test")
@Import(SecurityRulesTest.TestKeys.class)
class SecurityRulesTest {
    private static final KeyPair KEYS = keys();
    private static final KeyPair OTHER_KEYS = keys();
    private static final String PREVIEW = "/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9";

    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    @Test
    void monitoringReadsTheOutboxWithoutAToken() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("aquawise_outbox_waiting")));
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void publicPathsNeedNoToken() throws Exception {
        mvc.perform(get("/hello")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void everyApiAnswers401WithoutAToken() throws Exception {
        for (var request : List.of(get(PREVIEW),
                post("/api/v1/water-plans").contentType(APPLICATION_JSON).content("{}"),
                get("/api/v1/water-estimates/week/" + UUID.randomUUID()),
                post("/internal/water-estimates/season").contentType(APPLICATION_JSON).content("{}"),
                get("/api/v1/water-estimates/season?plotId=" + UUID.randomUUID()),
                post("/api/v1/water-estimates/season").contentType(APPLICATION_JSON).content("{}"),
                get("/actuator/metrics"))) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, org.hamcrest.Matchers.startsWith("Bearer")))
                    .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        }
    }

    @Test
    void aTokenSignedByAnotherKeyOrExpiredGives401() throws Exception {
        mvc.perform(withToken(get(PREVIEW), token(OTHER_KEYS, "farmer", 300))).andExpect(status().isUnauthorized());
        mvc.perform(withToken(get(PREVIEW), token(KEYS, "farmer", -600))).andExpect(status().isUnauthorized());
    }

    @Test
    void aValidTokenWithoutTheFarmerRoleGives403() throws Exception {
        mvc.perform(withToken(get(PREVIEW), token(KEYS, "viewer", 300))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(withToken(get("/actuator/metrics"), token(KEYS, "viewer", 300))).andExpect(status().isForbidden());
    }

    @Test
    void aFarmerTokenIsAccepted() throws Exception {
        mvc.perform(withToken(get(PREVIEW), token(KEYS, "farmer", 300))).andExpect(status().isOk())
                .andExpect(jsonPath("$.cropUseM3").value(34.5));
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String token(KeyPair keys, String role, int secondsToLive) {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer("https://fixture.invalid").subject("security-test-owner")
                .claim("realm_access", Map.of("roles", List.of(role)))
                .issueTime(Date.from(now.minusSeconds(120)))
                .expirationTime(Date.from(now.plusSeconds(secondsToLive))).build();
        var signed = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        try {
            signed.sign(new RSASSASigner((RSAPrivateKey) keys.getPrivate()));
            return signed.serialize();
        } catch (JOSEException error) {
            throw new IllegalStateException(error);
        }
    }

    private static KeyPair keys() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException(error);
        }
    }

    /** Replaces the Keycloak key download: this test trusts only its own public key. */
    @TestConfiguration(proxyBeanMethods = false)
    static class TestKeys {
        @Bean
        JwtDecoder testJwtDecoder() {
            return NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEYS.getPublic()).build();
        }
    }
}
