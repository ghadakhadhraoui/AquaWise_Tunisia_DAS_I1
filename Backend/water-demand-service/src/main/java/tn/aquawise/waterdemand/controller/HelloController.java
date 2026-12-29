package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public check used by the team to see that MS4 answers. */
@Hidden
@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "Hello from MS4";
    }
}
