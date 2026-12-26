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
class InternalAccessControllerTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final HttpClient client = HttpClient.newHttpClient();

    private String farmId;
    private String plotId;

    private void mockToken(String token, String subject) {
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("realm_access",
                        Map.of("roles", List.of("farmer")))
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

    private String farmAccessPath() {
        return "/internal/farms/" + farmId + "/access";
    }

    private String plotAccessPath() {
        return "/internal/plots/" + plotId + "/access";
    }

    @BeforeEach
    void setUp() throws Exception {

        mockToken("owner-token", "internal-test-owner");
        mockToken("other-token", "internal-test-other");

        String farm = """
                {
                    "name": "Internal Access Test Farm",
                    "latitude": 34.7,
                    "longitude": 10.7,
                    "areaM2": 10000
                }
                """;

        var farmResponse = send(
                "POST", "/api/v1/farms", "owner-token", farm
        );

        assertEquals(201, farmResponse.statusCode(),
                farmResponse.body());

        farmId = extractId(farmResponse.body());

        String plot = """
                {
                    "name": "Internal Access Test Plot",
                    "areaM2": 5000,
                    "irrigationMethod": "DRIP",
                    "efficiencyFraction": 0.90,
                    "flowLps": 2.5
                }
                """;

        var plotResponse = send(
                "POST",
                "/api/v1/farms/" + farmId + "/plots",
                "owner-token",
                plot
        );

        assertEquals(201, plotResponse.statusCode(),
                plotResponse.body());

        plotId = extractId(plotResponse.body());
    }

    @Test
    void ownerCanAccessFarm() throws Exception {
        var response = send(
                "GET", farmAccessPath(), "owner-token", null
        );

        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains(farmId));
        assertTrue(response.body().contains("internal-test-owner"));
        assertTrue(Pattern.compile("\"allowed\"\\s*:\\s*true")
                .matcher(response.body()).find());
    }

    @Test
    void ownerCanAccessPlot() throws Exception {
        var response = send(
                "GET", plotAccessPath(), "owner-token", null
        );

        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains(plotId));
        assertTrue(response.body().contains(farmId));
        assertTrue(response.body().contains("\"FARM\""));
        assertTrue(Pattern.compile("\"allowed\"\\s*:\\s*true")
                .matcher(response.body()).find());
    }

    @Test
    void anotherFarmerCannotAccessFarm() throws Exception {
        assertEquals(403,
                send("GET", farmAccessPath(),
                        "other-token", null).statusCode());
    }

    @Test
    void anotherFarmerCannotAccessPlot() throws Exception {
        assertEquals(403,
                send("GET", plotAccessPath(),
                        "other-token", null).statusCode());
    }

    @Test
    void unknownFarmReturns404() throws Exception {
        assertEquals(404,
                send("GET",
                        "/internal/farms/" + UUID.randomUUID() + "/access",
                        "owner-token", null).statusCode());
    }

    @Test
    void unknownPlotReturns404() throws Exception {
        assertEquals(404,
                send("GET",
                        "/internal/plots/" + UUID.randomUUID() + "/access",
                        "owner-token", null).statusCode());
    }

    @Test
    void farmAccessWithoutTokenReturns401() throws Exception {
        assertEquals(401,
                send("GET", farmAccessPath(),
                        null, null).statusCode());
    }

    @Test
    void plotAccessWithoutTokenReturns401() throws Exception {
        assertEquals(401,
                send("GET", plotAccessPath(),
                        null, null).statusCode());
    }
}
