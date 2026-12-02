package tn.aquawise.waterdemand.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI waterDemandOpenApi(@Value("${info.app.version}") String version) {
        return new OpenAPI().info(new Info()
                .title("AquaWise — Water Demand Estimates API")
                .description("Crop water demand estimation using the FAO-56 single crop coefficient method.")
                .version(version));
    }
}
