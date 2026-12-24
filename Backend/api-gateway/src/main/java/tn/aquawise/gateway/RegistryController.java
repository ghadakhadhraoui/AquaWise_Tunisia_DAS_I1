package tn.aquawise.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.MediaType;
import reactor.core.publisher.Mono;

// Read-only registry view for the existing Angular monitor.
@RestController
class RegistryController {
    private final WebClient registry;
    RegistryController(@Value("${eureka.client.service-url.defaultZone}") String url) {
        registry = WebClient.create(url);
    }

    @GetMapping(value="/eureka/apps", produces="application/json")
    Mono<String> apps() {
        return registry.get().uri("apps").accept(MediaType.APPLICATION_JSON).retrieve().bodyToMono(String.class);
    }
}
