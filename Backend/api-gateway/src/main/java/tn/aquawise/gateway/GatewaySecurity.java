package tn.aquawise.gateway;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.*;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

@Configuration
class GatewaySecurity {
    @Bean
    SecurityWebFilterChain gateway(ServerHttpSecurity http) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(a -> a
                .pathMatchers("/actuator/health", "/ms*/swagger-ui/**", "/ms*/swagger-ui.html",
                              "/ms*/v3/api-docs", "/ms*/v3/api-docs/**").permitAll()
                .pathMatchers("/ms*/internal/**", "/leaf/predict-leaf", "/leaf/screen").denyAll()
                .anyExchange().hasRole("farmer"))
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwt -> {
                Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
                boolean farmer = realm != null && realm.get("roles") instanceof Collection<?> roles
                        && roles.contains("farmer");
                return Mono.just(new JwtAuthenticationToken(jwt, farmer
                    ? List.of(new SimpleGrantedAuthority("ROLE_farmer")) : List.of()));
            }))).build();
    }
}
