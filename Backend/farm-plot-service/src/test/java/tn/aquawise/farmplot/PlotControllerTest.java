package tn.aquawise.farmplot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ActiveProfiles("test")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false"
)
class PlotControllerTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final HttpClient client = HttpClient.newHttpClient();

    private String farmId;

    private static final String VALID_PLOT = """
            {
                "name": "Test Olive Plot",
                "areaM2": 5000,
                "irrigationMethod": "DRIP",
                "efficiencyFraction": 0.90,
                "flowLps": 2.5
            }
            """;

    private void mockToken(String token, String subject, String role) {
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();

        when(jwtDecoder.decode(token)).thenReturn(jwt);
    }

    private HttpResponse<String> send(
            String method, String path, String token, String body
    ) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path));

        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");
        }

        builder.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private String extractId(String body) {
        var matcher = Pattern.compile(
                "\"id\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(body);

        assertTrue(matcher.find(), body);
        return matcher.group(1);
    }

    private String farmPlotsPath() {
        return "/api/v1/farms/" + farmId + "/plots";
    }

    @BeforeEach
    void setUp() throws Exception {
        mockToken("owner-token", "plot-test-owner", "farmer");

        String farm = """
                {
                    "name": "Plot Controller Test Farm",
                    "latitude": 34.7,
                    "longitude": 10.7,
                    "areaM2": 10000
                }
                """;

        var response = send(
                "POST", "/api/v1/farms", "owner-token", farm
        );

        assertEquals(201, response.statusCode(), response.body());
        farmId = extractId(response.body());
    }

    private String createPlot() throws Exception {
        var response = send(
                "POST", farmPlotsPath(), "owner-token", VALID_PLOT
        );

        assertEquals(201, response.statusCode(), response.body());
        return extractId(response.body());
    }

    @Test
    void unauthenticatedReturns401() throws Exception {
        assertEquals(401,
                send("GET", farmPlotsPath(), null, null).statusCode());
    }

    @Test
    void viewerReturns403() throws Exception {
        mockToken("viewer-token", "test-viewer", "viewer");

        assertEquals(403,
                send("GET", farmPlotsPath(),
                        "viewer-token", null).statusCode());
    }

    @Test
    void createValidPlotReturns201() throws Exception {
        var response = send(
                "POST", farmPlotsPath(), "owner-token", VALID_PLOT
        );

        assertEquals(201, response.statusCode());
        assertTrue(response.body().contains("Test Olive Plot"));
        assertTrue(response.body().contains("\"FARM\""));
    }

    @Test
    void listFarmPlotsReturns200() throws Exception {
        createPlot();

        var response = send(
                "GET", farmPlotsPath(), "owner-token", null
        );

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Test Olive Plot"));
    }

    @Test
    void getPlotReturns200() throws Exception {
        String plotId = createPlot();

        var response = send(
                "GET", "/api/v1/plots/" + plotId, "owner-token", null
        );

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(plotId));
    }

    @Test
    void invalidAreaReturns400() throws Exception {
        String invalid = VALID_PLOT.replace("5000", "-100");

        assertEquals(400,
                send("POST", farmPlotsPath(),
                        "owner-token", invalid).statusCode());
    }

    @Test
    void anotherFarmerReturns403() throws Exception {
        String plotId = createPlot();

        mockToken("other-token", "another-farmer", "farmer");

        assertEquals(403,
                send("GET", "/api/v1/plots/" + plotId,
                        "other-token", null).statusCode());
    }

    @Test
    void unknownPlotReturns404() throws Exception {
        assertEquals(404,
                send("GET", "/api/v1/plots/" + UUID.randomUUID(),
                        "owner-token", null).statusCode());
    }

    @Test
    void exceedingFarmAreaReturns409() throws Exception {
        createPlot();

        String oversized = VALID_PLOT.replace("5000", "6000");

        assertEquals(409,
                send("POST", farmPlotsPath(),
                        "owner-token", oversized).statusCode());
    }

    @Test
    void updateIrrigationReturns200() throws Exception {
        String plotId = createPlot();

        String setup = """
                {
                    "irrigationMethod": "SPRINKLER",
                    "efficiencyFraction": 0.85,
                    "flowLps": 3.0
                }
                """;

        var response = send(
                "PUT",
                "/api/v1/plots/" + plotId + "/irrigation-setup",
                "owner-token",
                setup
        );

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("SPRINKLER"));
    }
}
