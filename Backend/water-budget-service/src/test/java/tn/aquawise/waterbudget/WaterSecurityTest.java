package tn.aquawise.waterbudget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.repository.WaterSourceRepository;

/** Real HTTP requests through the security filter. Only the check of the token signature is replaced. */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:security"})
class WaterSecurityTest {
    private static final String BASIN = "{\"name\":\"Basin\",\"type\":\"BASIN\",\"region\":\"Kairouan\",\"capacityM3\":200,\"currentLevelM3\":150}";

    @LocalServerPort int port;
    @Autowired WaterSourceRepository sources;
    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void tokens() {
        sources.deleteAll();
        when(decoder.decode(anyString())).thenAnswer(call -> {
            String token = call.getArgument(0); // "name" or "name-norole"
            List<String> roles = token.endsWith("-norole") ? List.of() : List.of("farmer");
            return Jwt.withTokenValue(token).header("alg", "none").subject(token.replace("-norole", ""))
                    .claim("realm_access", Map.of("roles", roles)).build();
        });
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private long createBasin() throws Exception {
        assertThat(send("POST", "/api/v1/water-sources", "ahmed", BASIN).statusCode()).isEqualTo(201);
        return sources.findAll().get(0).getId();
    }

    @Test
    void withoutTokenIs401() throws Exception {
        assertThat(send("GET", "/api/v1/water-sources", null, null).statusCode()).isEqualTo(401);
    }

    @Test
    void withoutFarmerRoleIs403() throws Exception {
        assertThat(send("GET", "/api/v1/water-sources", "ahmed-norole", null).statusCode()).isEqualTo(403);
    }

    @Test
    void onlyTheOwnerReadsASource() throws Exception {
        long id = createBasin();
        assertThat(send("GET", "/api/v1/water-sources/" + id, "ahmed", null).statusCode()).isEqualTo(200);
        assertThat(send("GET", "/api/v1/water-sources/" + id, "sami", null).statusCode()).isEqualTo(403);
    }

    @Test
    void capacityBelowTheKeptLevelIs400() throws Exception {
        long id = createBasin();
        String smaller = "{\"name\":\"Basin\",\"type\":\"BASIN\",\"region\":\"Kairouan\",\"capacityM3\":100}";
        assertThat(send("PUT", "/api/v1/water-sources/" + id, "ahmed", smaller).statusCode()).isEqualTo(400);
        assertThat(sources.findById(id).orElseThrow().getCapacityM3()).isEqualTo(200.0);
    }

    @Test
    void aSourceWithoutOwnerIsNotGivenAway() throws Exception {
        WaterSource old = new WaterSource();
        old.setName("Old basin");
        sources.save(old);
        assertThat(send("GET", "/api/v1/water-sources", "ahmed", null).body()).isEqualTo("[]");
        assertThat(sources.findById(old.getId()).orElseThrow().getOwnerSub()).isNull();
    }
}
