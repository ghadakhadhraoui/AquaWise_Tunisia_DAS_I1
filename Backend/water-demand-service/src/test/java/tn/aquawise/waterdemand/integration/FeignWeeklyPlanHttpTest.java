package tn.aquawise.waterdemand.integration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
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
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ms4-feign-http-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "eureka.client.enabled=false",
        "spring.cloud.openfeign.client.config.ms2-weather.readTimeout=400"
})
@ActiveProfiles("test")
@Import(FeignWeeklyPlanHttpTest.TrustedTestDecoder.class)
class FeignWeeklyPlanHttpTest {
    private static final String PATH = "/api/v1/water-estimates/week";
    private static final String PLANTING = "7b0c0000-0000-4000-8000-000000000012";
    private static final String PLOT = "c41d0000-0000-4000-8000-000000000007";
    private static final String FARM = "9e2b0000-0000-4000-8000-000000000003";
    private static final String OWNER = "weekly-http-fixture-owner";
    private static final String ISSUER = "https://fixture.invalid";
    private static final String AUDIENCE = "fixture-ms4";
    private static final KeyPair KEYS = signingKeys();
    private static final String TOKEN = signedToken(AUDIENCE);
    private static final String AUTHORIZATION = "Bearer " + TOKEN;
    private static final LocalDate START = LocalDate.of(2027, 7, 5);
    private static final String BODY = """
            {"plantingId":"%s","startDate":"2027-07-05","days":7}
            """.formatted(PLANTING);

    private static final List<Exchange> EXCHANGES = new CopyOnWriteArrayList<>();
    private static final Stub CROP = new Stub("ms3-crop-suitability");
    private static final Stub FARM_PLOT = new Stub("ms1-farm-plot");
    private static final Stub WEATHER = new Stub("ms2-agro-environment");

    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry properties) {
        for (var stub : List.of(CROP, FARM_PLOT, WEATHER)) {
            properties.add("spring.cloud.discovery.client.simple.instances."
                    + stub.service + "[0].uri", stub::uri);
        }
    }

    @AfterAll
    static void stopServers() {
        List.of(CROP, FARM_PLOT, WEATHER).forEach(Stub::close);
    }

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate database;
    @Autowired ObjectMapper json;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;

    private MockMvc mvc;
    private ObjectNode crop;
    private ObjectNode plot;
    private ObjectNode weather;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        database.update("DELETE FROM daily_estimate");
        database.update("DELETE FROM week_estimate");
        database.update("DELETE FROM week_plan");
        EXCHANGES.clear();

        crop = object("""
                {"plantingId":"%s","plotId":"%s","farmId":"%s","cropCode":"TOMATO","profileVersion":1,
                 "source":"SYNTHETIC_FAO56_FIXTURE","days":[]}
                """.formatted(PLANTING, PLOT, FARM));
        plot = object("""
                {"id":"%s","farmId":"%s","areaM2":5000,"latitude":35.68,"longitude":10.10,
                 "irrigationMethod":"DRIP","efficiencyFraction":0.90,"efficiencyKind":"DECLARED"}
                """.formatted(PLOT, FARM));
        weather = object("""
                {"latitude":35.68,"longitude":10.10,"provider":"SYNTHETIC_HTTP_WEATHER_FIXTURE",
                 "fetchedAt":"2027-07-04T18:02:00Z","stale":true,"demoData":true,"days":[]}
                """);
        for (int day = 0; day < 7; day++) {
            String date = START.plusDays(day).toString();
            crop.withArray("days").add(object("""
                    {"date":"%s","stage":"MID","kc":1.15}
                    """.formatted(date)));
            weather.withArray("days").add(object("""
                    {"date":"%s","et0Mm":6.0,"rainMm":10.0,"dataKind":"FORECAST"}
                    """.formatted(date)));
        }
        CROP.ok(crop);
        FARM_PLOT.ok(plot);
        WEATHER.ok(weather);
    }

    @Test
    void createsThroughThreeDiscoveredHttpServersAndReadsWithoutCallingThemAgain() throws Exception {
        var created = create().andExpect(status().isCreated())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.totals.cropUseM3").value(241.5))
                .andExpect(jsonPath("$.totals.grossM3").value(
                        comparesEqualTo(new BigDecimal("268.333333333333333333333333333331")), BigDecimal.class))
                .andExpect(jsonPath("$.totals.forecastRainMm").value(70))
                .andExpect(jsonPath("$.demoData").value(true))
                .andExpect(jsonPath("$.inputs.weatherStale").value(true))
                .andExpect(jsonPath("$.inputs.weatherProvider").value("SYNTHETIC_HTTP_WEATHER_FIXTURE"))
                .andExpect(jsonPath("$.inputs.weatherKind").value("FORECAST"))
                .andReturn().getResponse();
        assertThat(EXCHANGES).extracting(Exchange::service).containsExactly(CROP.service, FARM_PLOT.service, WEATHER.service);
        assertThat(EXCHANGES).allSatisfy(exchange -> {
            assertThat(exchange.method()).isEqualTo("GET");
            assertThat(exchange.authorization()).containsExactly(AUTHORIZATION);
            assertThat(exchange.ownerHeader()).isNull();
        });

        assertThat(EXCHANGES.get(0).uri().getPath()).isEqualTo("/internal/plantings/" + PLANTING + "/kc");
        assertThat(query(EXCHANGES.get(0))).containsExactlyInAnyOrder("from=2027-07-05", "to=2027-07-11");
        assertThat(EXCHANGES.get(1).uri().getPath()).isEqualTo("/api/v1/plots/" + PLOT);
        assertThat(EXCHANGES.get(1).uri().getRawQuery()).isNull();
        assertThat(EXCHANGES.get(2).uri().getPath()).isEqualTo("/internal/weather/daily");
        assertThat(query(EXCHANGES.get(2))).containsExactlyInAnyOrder("lat=35.68", "lon=10.1",
                "from=2027-07-05", "to=2027-07-11");

        assertThat(database.queryForObject("SELECT COUNT(*) FROM daily_estimate", Long.class)).isEqualTo(7);
        assertThat(database.queryForObject("SELECT owner_sub FROM week_plan", byte[].class))
                .isEqualTo(OWNER.getBytes(StandardCharsets.UTF_8));

        mvc.perform(get(created.getHeader("Location")).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION))
                .andExpect(status().isOk()).andExpect(content().json(created.getContentAsString()));
        assertThat(EXCHANGES).hasSize(3);
    }

    @Test
    void rejectsAnonymousAndUnvalidatedTokensBeforeProviderCalls() throws Exception {
        mvc.perform(post(PATH).header("ownerSub", OWNER).contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer arbitrary-token")
                        .contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken("wrong-audience"))
                        .contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        assertThat(EXCHANGES).isEmpty();
        assertNoRows();
    }

    @Test
    void rejectsAValidTokenWithoutTheFarmerRoleBeforeProviderCalls() throws Exception {
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + signedToken(AUDIENCE, "viewer"))
                        .contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        assertThat(EXCHANGES).isEmpty();
        assertNoRows();
    }

    @Test
    void rejectsMissingEt0AfterAllThreeHttpCalls() throws Exception {
        ((ObjectNode) weather.path("days").get(2)).putNull("et0Mm");
        WEATHER.ok(weather);
        create().andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("ET0_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("et0Mm 2027-07-07"));
        assertThat(EXCHANGES).hasSize(3);
        assertNoRows();
    }

    @Test
    void rejectsMissingKcBeforeRequestingPlotOrWeather() throws Exception {
        crop.withArray("days").remove(1);
        CROP.ok(crop);
        create().andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("KC_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("kc 2027-07-06"));
        assertThat(EXCHANGES).extracting(Exchange::service).containsExactly(CROP.service);
        assertNoRows();
    }

    @Test
    void preservesUnknownIrrigationEfficiency() throws Exception {
        plot.putNull("efficiencyFraction").put("efficiencyKind", "UNKNOWN");
        FARM_PLOT.ok(plot);
        String payload = create().andExpect(status().isCreated()).andExpect(jsonPath("$.totals.grossKind").value("UNKNOWN"))
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(payload).path("totals").path("grossM3").isNull()).isTrue();
        assertThat(database.queryForObject("SELECT COUNT(gross_m3) FROM daily_estimate", Long.class)).isZero();
    }

    @Test
    void rejectsNumericIdsAndForeignFarmIds() throws Exception {
        plot.put("id", 42);
        FARM_PLOT.ok(plot);
        create().andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("FARM_INVALID_DATA"));

        plot.put("id", PLOT).put("farmId", "7b0c0000-0000-4000-8000-000000000012");
        FARM_PLOT.ok(plot);
        create().andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.missing[0]").value("farmId"));
        assertThat(EXCHANGES).extracting(Exchange::service)
                .containsExactly(CROP.service, FARM_PLOT.service, CROP.service, FARM_PLOT.service);
        assertNoRows();
    }

    @Test
    void rejectsIncompatibleWeatherKindAndMalformedPayload() throws Exception {
        ((ObjectNode) weather.path("days").get(0)).put("dataKind", "SCENARIO");
        WEATHER.ok(weather);
        create().andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.missing[0]").value("dataKind 2027-07-05"));
        WEATHER.response = new Response(200, "{", 0, null);
        create().andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.missing[0]").value("response"));
        assertNoRows();
    }

    @Test
    void retains404And403And401FromProviders() throws Exception {
        FARM_PLOT.fail(404);
        create().andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("FARM_NOT_FOUND"));
        FARM_PLOT.fail(403);
        create().andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FARM_NOT_OWNED"));
        FARM_PLOT.fail(401);
        create().andExpect(status().isUnauthorized()).andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("FARM_UNAUTHORIZED"));
        assertThat(EXCHANGES).noneMatch(exchange -> exchange.service().equals(WEATHER.service));
        assertNoRows();
    }

    @Test
    void mapsServerFailureAndReadTimeoutTo503WithNoPartialPlanOrRetry() throws Exception {
        WEATHER.fail(500);
        create().andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("WEATHER_UNAVAILABLE"));
        WEATHER.response = new Response(200, weather.toString(), 1800, null);
        create().andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("WEATHER_UNAVAILABLE"));
        assertThat(EXCHANGES.stream().filter(exchange -> exchange.service().equals(WEATHER.service))).hasSize(2);
        assertNoRows();
    }

    @Test
    void doesNotFollowAnUpstreamRedirectWithTheBearerToken() throws Exception {
        CROP.response = new Response(302, "{}", 0, FARM_PLOT.uri() + "/unexpected");
        create().andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("CROP_SERVICE_UNAVAILABLE"));
        assertThat(EXCHANGES).extracting(Exchange::service).containsExactly(CROP.service);
        assertNoRows();
    }

    private ResultActions create() throws Exception {
        return mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                .header("ownerSub", "untrusted-owner-header").contentType(APPLICATION_JSON).content(BODY));
    }

    private void assertNoRows() {
        for (String table : List.of("week_plan", "week_estimate", "daily_estimate")) {
            assertThat(database.queryForObject("SELECT COUNT(*) FROM " + table, Long.class)).isZero();
        }
    }

    private ObjectNode object(String payload) {
        return (ObjectNode) json.readTree(payload);
    }

    private static List<String> query(Exchange exchange) {
        var result = new ArrayList<String>();
        for (String pair : exchange.uri().getRawQuery().split("&")) {
            result.add(URLDecoder.decode(pair, StandardCharsets.UTF_8));
        }
        return result;
    }

    private static KeyPair signingKeys() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Could not generate the test signing key", error);
        }
    }

    private static String signedToken(String audience) {
        return signedToken(audience, "farmer");
    }

    /** Same shape as a Keycloak token: the realm roles are in realm_access.roles. */
    private static String signedToken(String audience, String role) {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(ISSUER).subject(OWNER).audience(audience)
                .claim("realm_access", java.util.Map.of("roles", List.of(role)))
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300))).build();
        var signed = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        try {
            signed.sign(new RSASSASigner((RSAPrivateKey) KEYS.getPrivate()));
            return signed.serialize();
        } catch (JOSEException error) {
            throw new IllegalStateException("Could not sign the test JWT", error);
        }
    }

    private record Exchange(String service, String method, URI uri, List<String> authorization, String ownerHeader) {}
    private record Response(int status, String body, long delayMillis, String location) {}

    private static final class Stub implements AutoCloseable {
        private final String service;
        private final HttpServer server;
        private final ExecutorService executor = Executors.newCachedThreadPool();
        private volatile Response response = new Response(503, "{}", 0, null);

        private Stub(String service) {
            this.service = service;
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
            server.createContext("/", this::reply);
            server.setExecutor(executor);
            server.start();
        }

        private void reply(HttpExchange exchange) throws IOException {
            try (exchange) {
                var headers = exchange.getRequestHeaders().get(HttpHeaders.AUTHORIZATION);
                EXCHANGES.add(new Exchange(service, exchange.getRequestMethod(), exchange.getRequestURI(),
                        headers == null ? List.of() : List.copyOf(headers), exchange.getRequestHeaders().getFirst("ownerSub")));
                Response current = response;
                try {
                    Thread.sleep(current.delayMillis());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    return;
                }
                exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, APPLICATION_JSON.toString());
                if (current.location() != null) {
                    exchange.getResponseHeaders().set(HttpHeaders.LOCATION, current.location());
                }
                byte[] body = current.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(current.status(), body.length);
                exchange.getResponseBody().write(body);
            }
        }

        private String uri() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        private void ok(ObjectNode body) {
            response = new Response(200, body.toString(), 0, null);
        }

        private void fail(int status) {
            response = new Response(status, "{}", 0, null);
        }

        @Override
        public void close() {
            server.stop(0);
            executor.shutdownNow();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TrustedTestDecoder {
        @Bean
        JwtDecoder fixtureJwtDecoder() {
            var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEYS.getPublic()).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(ISSUER),
                    new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                            audiences -> audiences != null && audiences.contains(AUDIENCE))));
            return decoder;
        }
    }
}
