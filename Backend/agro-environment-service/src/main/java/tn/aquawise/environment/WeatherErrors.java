package tn.aquawise.environment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/** Same error answers for the daily weather, the plot environment, the alerts and the climate. */
@RestControllerAdvice
class WeatherErrors {
    @ExceptionHandler(WeatherUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    DailyWeatherController.ApiError unavailable(WeatherUnavailableException error) {
        return new DailyWeatherController.ApiError("WEATHER_UNAVAILABLE", error.getMessage(), List.of());
    }
}

@RestControllerAdvice(assignableTypes = ClimateController.class)
class ClimateErrors {
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    DailyWeatherController.ApiError invalid(IllegalArgumentException error) {
        return new DailyWeatherController.ApiError("INVALID_CLIMATE_REQUEST", error.getMessage(), List.of());
    }
}
