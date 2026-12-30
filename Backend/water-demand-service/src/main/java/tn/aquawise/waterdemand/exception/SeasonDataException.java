package tn.aquawise.waterdemand.exception;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * A seasonal calculation is not possible. On the internal endpoint (MS5) Spring turns it into a ProblemDetail, as
 * before; on the public endpoints SeasonalEstimateExceptionHandler turns it into {code, message, missing}.
 */
public class SeasonDataException extends ResponseStatusException {
    private final String code;
    private final List<String> missing;

    public SeasonDataException(HttpStatus status, String code, String message, List<String> missing) {
        super(status, message);
        this.code = code;
        this.missing = List.copyOf(missing);
    }

    public SeasonDataException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    public String code() { return code; }
    public List<String> missing() { return missing; }
}
