package tn.aquawise.cropsuitability;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.cloud.openfeign.EnableFeignClients
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",
        type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
@io.swagger.v3.oas.annotations.OpenAPIDefinition(
        servers=@io.swagger.v3.oas.annotations.servers.Server(url="/ms3"),
        security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@SpringBootApplication
public class CropSuitabilityApplication {

    public static void main(String[] args) {
        SpringApplication.run(CropSuitabilityApplication.class, args);
    }
}
