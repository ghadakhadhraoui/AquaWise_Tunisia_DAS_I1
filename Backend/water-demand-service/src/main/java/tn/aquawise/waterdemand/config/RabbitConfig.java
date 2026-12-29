package tn.aquawise.waterdemand.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** MS4 only publishes. MS5 and MS6 declare their own queues and bind them to this exchange. */
@Configuration
public class RabbitConfig {
    public static final String EXCHANGE = "aquawise.events";

    @Bean
    TopicExchange aquawiseEvents() {
        return new TopicExchange(EXCHANGE);
    }
}
