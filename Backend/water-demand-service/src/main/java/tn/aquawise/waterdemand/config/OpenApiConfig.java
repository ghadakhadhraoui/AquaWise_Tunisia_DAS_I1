package tn.aquawise.waterdemand.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/** Swagger: http://localhost:18080/ms4/swagger-ui/index.html through the Gateway. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "MS4 Water Demand Estimates", version = "v1", description = """
                Crop water demand with the FAO-56 single crop coefficient method.
                ETc (mm) = ET0 (mm) × Kc; crop use (m³) = ETc × area (m²) / 1000;
                gross volume (m³) = crop use / irrigation efficiency (0 to 1).
                Every endpoint needs a Keycloak bearer token of the aquawise realm with the role farmer."""),
        servers = @Server(url = "/ms4", description = "Through the API Gateway"),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
