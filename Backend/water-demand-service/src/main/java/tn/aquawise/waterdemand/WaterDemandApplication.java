package tn.aquawise.waterdemand;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.cloud.openfeign.EnableFeignClients
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",
        type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
@io.swagger.v3.oas.annotations.OpenAPIDefinition(
        servers=@io.swagger.v3.oas.annotations.servers.Server(url="/ms4"),
        security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@SpringBootApplication
public class WaterDemandApplication {

    public static void main(String[] args) {
        SpringApplication.run(WaterDemandApplication.class, args);
    }
}
