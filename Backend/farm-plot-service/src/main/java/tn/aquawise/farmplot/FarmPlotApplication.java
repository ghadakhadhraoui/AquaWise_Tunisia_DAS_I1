
package tn.aquawise.farmplot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@EnableFeignClients
@SpringBootApplication
public class FarmPlotApplication {

    public static void main(String[] args) {
        SpringApplication.run(FarmPlotApplication.class, args);
    }
}
