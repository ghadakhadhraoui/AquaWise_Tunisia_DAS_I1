package tn.aquawise.waterbudget;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.cloud.openfeign.EnableFeignClients @SpringBootApplication
public class WaterBudgetApplication {

    public static void main(String[] args) {
        SpringApplication.run(WaterBudgetApplication.class, args);
    }
}
