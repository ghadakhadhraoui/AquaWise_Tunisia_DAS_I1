package tn.aquawise.farmplot.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(
        name = "ms2-agro-environment"
)
public interface AgroEnvironmentClient {

    @GetMapping("/hello")
    String getHelloFromMS2();
}