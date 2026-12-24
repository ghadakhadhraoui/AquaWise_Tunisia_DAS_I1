package tn.aquawise.farmplot;
import org.springframework.web.bind.annotation.*;
@RestController
class ServiceCheck {
    @GetMapping("/hello") String hello() { return "Hello from MS1"; }
}
