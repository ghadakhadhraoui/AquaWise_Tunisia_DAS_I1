package tn.aquawise.environment;

import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds to Swagger the refusals that every farmer endpoint of MS2 can give. */
@Configuration
class OpenApiAnswers {
    private static final Map<String, String> REFUSALS = Map.of(
            "401", "Missing or invalid token",
            "403", "Not a farmer, or the plot of another farmer",
            "404", "Plot, condition, alert or notification not found");

    @Bean
    OpenApiCustomizer refusals() {
        return api -> api.getPaths().forEach((path, item) -> {
            if (!path.startsWith("/api/v1/environment")) return;
            item.readOperations().forEach(operation -> REFUSALS.forEach((code, text) ->
                    operation.getResponses().putIfAbsent(code, new ApiResponse().description(text))));
        });
    }
}
