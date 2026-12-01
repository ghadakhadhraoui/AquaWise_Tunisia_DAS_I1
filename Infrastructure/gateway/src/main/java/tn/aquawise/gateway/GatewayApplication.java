package tn.aquawise.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("ms2-hello", route -> route.path("/api/ms2/hello")
                        .filters(filters -> filters.setPath("/hello"))
                        .uri("lb://ms2-agro-environment"))
                .route("ms2-openapi", route -> route.path("/api/ms2/v3/api-docs")
                        .filters(filters -> filters.stripPrefix(2))
                        .uri("lb://ms2-agro-environment"))
                .route("ms2-environment", route -> route.path("/api/v1/environment/**")
                        .uri("lb://ms2-agro-environment"))
                .build();
    }
}
