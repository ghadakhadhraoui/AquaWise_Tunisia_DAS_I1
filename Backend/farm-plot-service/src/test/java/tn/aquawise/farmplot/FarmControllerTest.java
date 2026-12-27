package tn.aquawise.farmplot;

import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ActiveProfiles("test")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false"
)
class FarmControllerTest {

    @LocalServerPort
    private int port;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final HttpClient client = HttpClient.newHttpClient();

    private void mockToken(String token, String role) {
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject("controller-test-" + role)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();

        when(jwtDecoder.decode(token)).thenReturn(jwt);
    }

    private HttpResponse<String> send(
            String method, String token, String body
    ) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + port + "/api/v1/farms"
                ));

        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        if ("POST".equals(method)) {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
        } else {
            builder.GET();
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private static final String VALID_FARM = """
            {
                "name": "Controller Test Farm",
                "latitude": 34.7,
                "longitude": 10.7,
                "areaM2": 10000
            }
            """;

    @Test
    void listFarmsWithoutTokenReturns401() throws Exception {
        assertEquals(401, send("GET", null, null).statusCode());
    }

    @Test
    void viewerCannotListFarms() throws Exception {
        mockToken("viewer-token", "viewer");

        assertEquals(403,
                send("GET", "viewer-token", null).statusCode());
    }

    @Test
    void farmerCanListFarms() throws Exception {
        mockToken("farmer-token", "farmer");

        HttpResponse<String> response =
                send("GET", "farmer-token", null);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().startsWith("["));
    }

    @Test
    void farmerCanCreateFarm() throws Exception {
        mockToken("farmer-token", "farmer");

        HttpResponse<String> response =
                send("POST", "farmer-token", VALID_FARM);

        assertEquals(201, response.statusCode());
        assertTrue(response.body().contains("Controller Test Farm"));
    }

    @Test
    void invalidFarmReturns400() throws Exception {
        mockToken("farmer-token", "farmer");

        String invalidFarm = """
                {
                    "name": "",
                    "latitude": 34.7,
                    "longitude": 10.7,
                    "areaM2": -100
                }
                """;

        assertEquals(400,
                send("POST", "farmer-token", invalidFarm).statusCode());
    }

    @Test
    void createFarmWithoutTokenReturns401() throws Exception {
        assertEquals(401,
                send("POST", null, VALID_FARM).statusCode());
    }
}