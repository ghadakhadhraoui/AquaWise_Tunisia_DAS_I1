package tn.aquawise.environment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",
        type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
@io.swagger.v3.oas.annotations.OpenAPIDefinition(
        servers=@io.swagger.v3.oas.annotations.servers.Server(url="/ms2"),
        security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@org.springframework.cloud.openfeign.EnableFeignClients
@SpringBootApplication
public class AgroEnvironmentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgroEnvironmentApplication.class, args);
    }
}
