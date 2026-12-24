package tn.aquawise.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@LoadBalancerClient(name = "MS5-WATER-BUDGET", configuration = RandomLoadBalancerConfig.class)
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

    @org.springframework.context.annotation.Profile("comparison")
    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
            // DYNAMIQUE : la Gateway demande l'adresse à Eureka
            .route("ms5", r -> r.path("/ms5/**")
                .filters(f -> f.stripPrefix(1))
                .uri("lb://MS5-WATER-BUDGET"))
            // Ancien alias conservé, avec découverte Eureka
            .route("ms5-static", r -> r.path("/static/ms5/**")
                .filters(f -> f.stripPrefix(2))
                .uri("lb://ms5-water-budget"))
            .build();
    }
}