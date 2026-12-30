package tn.aquawise.waterdemand.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tn.aquawise.waterdemand.dto.response.ApiError;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * MS4 is a resource server: it checks the Keycloak JWT itself (signature, issuer, expiry), even behind the Gateway.
 * No token or a bad token → 401. A valid token without the "farmer" role → 403.
 * Ownership (your plan, your plot) is checked later, in the services and by MS1/MS3.
 */
@Configuration
public class SecurityConfig {
    public static final String FARMER_ROLE = "farmer";

    private static final String[] PUBLIC_PATHS = {
            "/hello", "/actuator/health",
            "/actuator/prometheus", // Technical counters, no farmer data. The port is not published; the Gateway asks for a farmer.
            "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"};

    @Bean
    SecurityFilterChain api(HttpSecurity http, ObjectMapper json) throws Exception {
        AuthenticationEntryPoint unauthorized = unauthorized(json);
        AccessDeniedHandler forbidden = forbidden(json);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().hasRole(FARMER_ROLE))
                .oauth2ResourceServer(resource -> resource
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakRoleConverter()))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .build();
    }

    /** 401 with the header "WWW-Authenticate: Bearer" and a JSON body. */
    private static AuthenticationEntryPoint unauthorized(ObjectMapper json) {
        var bearerChallenge = new BearerTokenAuthenticationEntryPoint();
        return (request, response, error) -> {
            bearerChallenge.commence(request, response, error);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            json.writeValue(response.getOutputStream(), new ApiError(
                    "AUTHENTICATION_REQUIRED", "A valid bearer token is required.", List.of()));
        };
    }

    private static AccessDeniedHandler forbidden(ObjectMapper json) {
        return (request, response, error) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            json.writeValue(response.getOutputStream(), new ApiError(
                    "ACCESS_DENIED", "The farmer role is required.", List.of()));
        };
    }
}
