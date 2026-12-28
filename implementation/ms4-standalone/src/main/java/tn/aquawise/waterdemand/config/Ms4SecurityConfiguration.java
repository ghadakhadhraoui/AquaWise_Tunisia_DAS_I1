package tn.aquawise.waterdemand.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tn.aquawise.waterdemand.weekly.WeeklyPlan;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Configuration(proxyBeanMethods = false)
class Ms4SecurityConfiguration {
    @Bean
    @Order(1)
    @Profile("weekly-plans & weekly-feign")
    SecurityFilterChain weeklyBearerSecurity(HttpSecurity http, ObjectMapper json) throws Exception {
        var bearerChallenge = new BearerTokenAuthenticationEntryPoint();
        return http
                .securityMatcher("/api/v1/water-estimates/week", "/api/v1/water-estimates/week/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint((request, response, error) -> {
                            bearerChallenge.commence(request, response, error);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            json.writeValue(response.getOutputStream(), new WeeklyPlan.Error(
                                    "AUTHENTICATION_REQUIRED", "A valid bearer token is required.", List.of()));
                        })
                        .accessDeniedHandler((request, response, error) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            json.writeValue(response.getOutputStream(), new WeeklyPlan.Error(
                                    "ACCESS_DENIED", "Access to the requested data was denied.", List.of()));
                        }))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain existingMs4Endpoints(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }
}
