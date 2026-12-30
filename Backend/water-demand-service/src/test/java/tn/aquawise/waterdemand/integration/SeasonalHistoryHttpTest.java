package tn.aquawise.waterdemand.integration;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Seasonal history from the HTTP request to the database: signed tokens, the real security filters, and OpenFeign calls
 * to a local HTTP server that answers with the JSON shapes of MS1, MS2 and MS3.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ms4-season-http-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "eureka.client.enabled=false",
        "spring.cloud.openfeign.client.config.ms2-climate.readTimeout=400"
})
@ActiveProfiles("test")
@Import(SeasonalHistoryHttpTest.TestKeys.class)
class SeasonalHistoryHttpTest {
    private static final String PATH = "/api/v1/water-estimates/season";
    private static final String PLANTING = "7b0c0000-0000-4000-8000-000000000012";
    private static final String PLOT = "c41d0000-0000-4000-8000-000000000007";
    private static final String FARM = "9e2b0000-0000-4000-8000-000000000003";
    private static final String BODY = "{\"plantingId\":\"" + PLANTING + "\",\"fromMonth\":\"2027-07\",\"months\":1}";
    private static final KeyPair KEYS = keys();
    private static final String AHMED = token("ahmed", "farmer"), OTHER = token("other-farmer", "farmer"),
            VIEWER = token("viewer", "viewer");

    private static final String SEASON = "/internal/plantings/" + PLANTING, KC = SEASON + "/kc",
            PLOT_PATH = "/api/v1/plots/" + PLOT, CLIMATE = "/api/v1/climate/historical";

    private record Answer(int status, String body, long delayMillis) {}
    private record Call(String path, String authorization) {}

    private static final Map<String, Answer> ANSWERS = new ConcurrentHashMap<>();
    private static final List<Call> CALLS = new CopyOnWriteArrayList<>();
    private static final HttpServer PROVIDERS = start();

    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry properties) {
        for (String service : List.of("ms1-farm-plot", "ms2-agro-environment", "ms3-crop-suitability")) {
            properties.add("spring.cloud.discovery.client.simple.instances." + service + "[0].uri",
                    () -> "http://127.0.0.1:" + PROVIDERS.getAddress().getPort());
        }
    }

    @AfterAll
    static void stop() { PROVIDERS.stop(0); }

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate database;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        database.update("DELETE FROM seasonal_estimate_month");
        database.update("DELETE FROM seasonal_estimate");
        CALLS.clear();
        ok(SEASON, """
                {"plantingId":"%s","plotId":"%s","farmId":"%s","cropCode":"TOMATO","status":"ACTIVE",
                 "firstDay":"2027-04-01","lastDay":"2027-08-23"}""".formatted(PLANTING, PLOT, FARM));
        // As MS3 answers today: no demoData field, and a dayIndex that MS4 does not read.
        ok(KC, """
                {"plantingId":"%s","plotId":"%s","farmId":"%s","cropCode":"TOMATO","profileVersion":1,
                 "source":"FAO-56 Table 11 and FAO-56 Table 12","days":[%s]}""".formatted(PLANTING, PLOT, FARM,
                IntStream.rangeClosed(1, 31).mapToObj(day -> "{\"date\":\"" + LocalDate.of(2027, 7, day)
                        + "\",\"dayIndex\":" + (91 + day) + ",\"stage\":\"MID\",\"kc\":1.15}").collect(Collectors.joining(","))));
        ok(PLOT_PATH, """
                {"id":"%s","farmId":"%s","name":"Plot A","areaM2":5000,"latitude":35.68,"longitude":10.10,"irrigationMethod":"DRIP",
                 "efficiencyFraction":0.90,"efficiencyKind":"DECLARED","archived":false,"demoData":false}""".formatted(PLOT, FARM));
        ok(CLIMATE, """
                {"latitude":35.68,"longitude":10.10,"provider":"Open-Meteo archive","fromYear":2016,"toYear":2025,
                 "computedAt":"2026-12-30T01:51:11.105760Z","dataKind":"SCENARIO","demoData":false,"note":"Past years",
                 "months":[{"month":7,"et0LowMm":175,"et0TypicalMm":186,"et0HighMm":201,"rainLowMm":0,"rainTypicalMm":2,
                 "rainHighMm":9,"temperatureTypicalC":29.1}]}""");
    }

    @Test
    void savesThroughFeignThenReadsWithEveryProviderDown() throws Exception {
        String location = save(AHMED).andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputs.climateComputedAt").value("2026-12-30T01:51:11.105760Z"))
                .andExpect(jsonPath("$.inputs.kcSource").value("FAO-56 Table 11 and FAO-56 Table 12"))
                .andExpect(jsonPath("$.demoData").value(false))
                .andExpect(jsonPath("$.scenarios[1].totals.cropUseM3").value(1069.5))
                .andReturn().getResponse().getHeader("Location");
        assertThat(CALLS).extracting(Call::path).containsExactly(SEASON, KC, PLOT_PATH, CLIMATE);
        assertThat(CALLS).allSatisfy(call -> assertThat(call.authorization()).isEqualTo("Bearer " + AHMED));

        CALLS.clear();
        ANSWERS.replaceAll((path, answer) -> new Answer(503, "{}", 0));
        ask(get(location), AHMED).andExpect(status().isOk()).andExpect(jsonPath("$.inputs.climateToYear").value(2025));
        ask(get(PATH).param("plotId", PLOT), AHMED).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        ask(delete(location), AHMED).andExpect(status().isNoContent());
        assertThat(CALLS).isEmpty();
    }

    @Test
    void anonymousIs401AndAViewerIs403OnEveryEndpoint() throws Exception {
        String location = save(AHMED).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        CALLS.clear();
        for (int i = 0; i < 5; i++) {
            mvc.perform(endpoints(location).get(i)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
            ask(endpoints(location).get(i), VIEWER).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        assertThat(CALLS).isEmpty();
        ask(get(location), AHMED).andExpect(status().isOk());
    }

    @Test
    void anotherFarmerCannotReadCompareOrDelete() throws Exception {
        String location = save(AHMED).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        ask(get(location).header("ownerSub", "ahmed"), OTHER).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ESTIMATE_NOT_OWNED"));
        ask(delete(location), OTHER).andExpect(status().isForbidden());
        ask(get(PATH).param("plotId", PLOT), OTHER).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        // MS3 refuses a planting of someone else: nothing is saved for the caller.
        ANSWERS.put(SEASON, new Answer(403, "{}", 0));
        save(OTHER).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CROP_NOT_OWNED"));
        assertThat(rows()).isEqualTo(1);
    }

    @Test
    void aFailingProviderSavesNothing() throws Exception {
        ANSWERS.put(CLIMATE, new Answer(200, ANSWERS.get(CLIMATE).body(), 1500)); // longer than the timeout
        save(AHMED).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("CLIMATE_SERVICE_UNAVAILABLE"));
        ANSWERS.put(PLOT_PATH, new Answer(500, "{}", 0));
        save(AHMED).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("FARM_SERVICE_UNAVAILABLE"));
        ANSWERS.put(KC, new Answer(422, "{}", 0)); // MS3 after the harvest
        save(AHMED).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CROP_DATA_REFUSED"));
        ANSWERS.put(SEASON, new Answer(401, "{}", 0));
        save(AHMED).andExpect(status().isUnauthorized()).andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        assertThat(rows()).isZero();
    }

    private static List<MockHttpServletRequestBuilder> endpoints(String location) {
        String id = location.substring(location.lastIndexOf('/') + 1);
        return List.of(post(PATH).contentType(APPLICATION_JSON).content(BODY), get(PATH).param("plotId", PLOT), get(location),
                get(PATH + "/compare").param("first", id).param("second", id), delete(location));
    }

    private ResultActions save(String token) throws Exception {
        return ask(post(PATH).contentType(APPLICATION_JSON).content(BODY), token);
    }

    private ResultActions ask(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private long rows() { return database.queryForObject("SELECT COUNT(*) FROM seasonal_estimate", Long.class); }

    private static void ok(String path, String body) { ANSWERS.put(path, new Answer(200, body, 0)); }

    private static HttpServer start() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", SeasonalHistoryHttpTest::reply);
            server.start();
            return server;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static void reply(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            CALLS.add(new Call(path, exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION)));
            var answer = ANSWERS.getOrDefault(path, new Answer(404, "{}", 0));
            Thread.sleep(answer.delayMillis());
            byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, APPLICATION_JSON.toString());
            exchange.sendResponseHeaders(answer.status(), body.length);
            exchange.getResponseBody().write(body);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    /** Same shape as a Keycloak token: "sub" is the owner and realm_access.roles has the roles. */
    private static String token(String subject, String role) {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer("https://fixture.invalid").subject(subject)
                .claim("realm_access", Map.of("roles", List.of(role)))
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300))).build();
        var signed = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        try {
            signed.sign(new RSASSASigner((RSAPrivateKey) KEYS.getPrivate()));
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
