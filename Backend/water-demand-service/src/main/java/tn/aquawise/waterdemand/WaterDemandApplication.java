package tn.aquawise.waterdemand;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/** MS4 Water Demand Estimates. @EnableFeignClients finds the clients in the "client" package. */
@SpringBootApplication
@EnableFeignClients
@EnableScheduling
public class WaterDemandApplication {

    public static void main(String[] args) {
        SpringApplication.run(WaterDemandApplication.class, args);
    }
}
