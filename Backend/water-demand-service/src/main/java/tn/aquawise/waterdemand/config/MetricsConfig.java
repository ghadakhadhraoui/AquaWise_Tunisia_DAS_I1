package tn.aquawise.waterdemand.config;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.aquawise.waterdemand.repository.PlanEventRepository;

/** One business number for monitoring: it rises when RabbitMQ is stopped, and returns to 0 when it is back. */
@Configuration
public class MetricsConfig {

    @Bean
    MeterBinder outboxWaiting(PlanEventRepository events) {
        return registry -> Gauge.builder("aquawise.outbox.waiting", events, PlanEventRepository::countByPublishedFalse)
                .description("Plan events that RabbitMQ has not accepted yet")
                .register(registry);
    }
}
