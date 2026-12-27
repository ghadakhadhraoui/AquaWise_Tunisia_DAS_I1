package tn.aquawise.journal;

import java.util.UUID;
import java.util.Objects;
import feign.FeignException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Configuration
@Profile("!test")
@EnableFeignClients(clients = {FarmPlotClient.class, WeatherClient.class, LeafClient.class})
class FeignSetup {}

@Service
public class PlotAccessService {
    private final ObjectProvider<FarmPlotClient> client;
    private final Environment environment;
    public PlotAccessService(ObjectProvider<FarmPlotClient> client, Environment environment) {
        this.client = client;
        this.environment = environment;
    }
    /** The farmer's token, passed on to the other services. Null in tests without Keycloak. */
    static String bearer() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt
                ? "Bearer " + jwt.getToken().getTokenValue() : null;
    }
    public FarmPlotClient.PlotAccess check(UUID plotId) {
        if (environment.acceptsProfiles(Profiles.of("test"))) return null;
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid token is required.");
        }
        FarmPlotClient.PlotAccess access;
        try {
            access = client.getObject().check(plotId, "Bearer " + jwt.getToken().getTokenValue());
        } catch (FeignException e) {
            HttpStatus status = switch (e.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            };
            throw new ResponseStatusException(status, "MS1 plot access check failed.");
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS1 is unavailable.");
        }
        if (access == null || !access.allowed() || !plotId.equals(access.plotId())
                || jwt.getToken().getSubject() == null || !Objects.equals(jwt.getToken().getSubject(), access.ownerSub()) || access.farmId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Plot access denied.");
        }
        return access;
    }
}