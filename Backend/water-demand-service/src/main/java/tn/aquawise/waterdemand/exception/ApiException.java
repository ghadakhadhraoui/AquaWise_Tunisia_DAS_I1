package tn.aquawise.waterdemand.exception;

import org.springframework.http.HttpStatus;
import tn.aquawise.waterdemand.dto.response.ApiError;

import java.util.List;

/** A business error with its HTTP status and its JSON body (code, message, missing). */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final ApiError error;

    public ApiException(HttpStatus status, String code, String message, List<String> missing) {
        super(message);
        this.status = status;
        this.error = new ApiError(code, message, List.copyOf(missing));
    }

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    public HttpStatus getStatus() { return status; }
    public ApiError getError() { return error; }
}
