package tn.aquawise.environment.alerts;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Checks the forecast every hour, even when nobody has the site open. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Profile({"dev", "docker"})
class ForecastAlertSchedule {
    private static final Logger LOG = LoggerFactory.getLogger(ForecastAlertSchedule.class);
    private final ForecastAlertService service;

    ForecastAlertSchedule(ForecastAlertService service) { this.service = service; }

    @Scheduled(initialDelayString = "${ms2.forecast-alerts.first-check:PT1M}",
            fixedDelayString = "${ms2.forecast-alerts.every:PT1H}")
    void checkForecasts() {
        try {
            service.checkAllFarms();
        } catch (RuntimeException error) {
            LOG.warn("Forecast check skipped, next try at the usual time: {}", error.getMessage());
        }
    }
}
