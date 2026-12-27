package tn.aquawise.environment;

/** The weather provider did not give a usable answer. */
public class WeatherUnavailableException extends RuntimeException {
    public WeatherUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
