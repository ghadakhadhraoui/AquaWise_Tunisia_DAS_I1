package tn.aquawise.farmplot.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(
        name = "ms2-agro-environment",
        url = "http://localhost:8082"
)
public interface AgroEnvironmentClient {

    @GetMapping("/hello")
    String getHelloFromMS2();
}