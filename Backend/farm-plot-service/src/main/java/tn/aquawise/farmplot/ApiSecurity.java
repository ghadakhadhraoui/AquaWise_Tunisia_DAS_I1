package tn.aquawise.farmplot;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class ApiSecurity {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                // Stateless JWT authentication
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR
                        ).permitAll()

                        // =====================================
                        // PUBLIC ENDPOINTS
                        // =====================================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/hello",
                                "/farms/hello",
                                "/actuator/health",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // =====================================
                        // FARMER GET ENDPOINTS
                        // =====================================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/farms",
                                "/api/v1/farms/{farmId}/plots",
                                "/api/v1/plots/{plotId}",
                                "/farms/test-ms2"
                        ).hasRole("farmer")

                        // =====================================
                        // FARMER POST ENDPOINTS
                        // =====================================

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/farms",
                                "/api/v1/farms/{farmId}/plots"
                        ).hasRole("farmer")

                        // =====================================
                        // FARMER PUT ENDPOINTS
                        // =====================================

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/v1/plots/{plotId}/irrigation-setup"
                        ).hasRole("farmer")

                        // =====================================
                        // FARMER PATCH ENDPOINTS
                        // =====================================

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/v1/plots/{plotId}/archived"
                        ).hasRole("farmer")

                        // =====================================
                        // INTERNAL SERVICE ENDPOINTS
                        // =====================================

                        // This one route uses a separate, private MS1/MS2 service credential.
                        .requestMatchers(HttpMethod.GET, "/internal/monitoring/{id}").permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/internal/farms/{farmId}/access",
                                "/internal/plots/{plotId}/access"
                        ).hasRole("farmer")

                        // Deny all other endpoints
                        .anyRequest().denyAll()
                )

                // JWT authentication and role conversion
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(
                                        jwtAuthenticationConverter()
                                )
                        )
                );

        return http.build();
    }

    // =====================================
    // KEYCLOAK REALM ROLE CONVERTER
    // =====================================

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter scopeConverter =
                new JwtGrantedAuthoritiesConverter();

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            Collection<GrantedAuthority> authorities =
                    new ArrayList<>();

            // Preserve standard OAuth2 scope authorities

            Collection<GrantedAuthority> scopes =
                    scopeConverter.convert(jwt);

            if (scopes != null) {
                authorities.addAll(scopes);
            }

            // Extract Keycloak realm roles

            Object realmAccess =
                    jwt.getClaims().get("realm_access");

            if (realmAccess instanceof Map<?, ?> realm
                    && realm.get("roles")
                    instanceof Collection<?> roles) {

                for (Object role : roles) {

                    if (role instanceof String roleName
                            && !roleName.isBlank()) {

                        authorities.add(
                                new SimpleGrantedAuthority(
                                        "ROLE_" + roleName
                                )
                        );
                    }
                }
            }

            return authorities;
        });

        return converter;
    }
}