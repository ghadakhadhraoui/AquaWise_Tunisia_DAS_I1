package tn.aquawise.farmplot.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public record ApiError(
            String code,
            String message,
            List<String> missing
    ) {
    }

    // =====================================
    // APPLICATION EXCEPTIONS
    // =====================================

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatusException(
            ResponseStatusException exception) {

        String reason = exception.getReason();

        String code = "HTTP_" + exception.getStatusCode().value();

        String message = reason == null
                ? "Request failed"
                : reason;

        if ("Farm not found".equals(reason)) {

            code = "FARM_NOT_FOUND";

        } else if ("Plot not found".equals(reason)) {

            code = "PLOT_NOT_FOUND";

        } else if ("FARM_NOT_OWNED".equals(reason)) {

            code = "FARM_NOT_OWNED";
            message = "This farm belongs to another user or has no assigned owner.";

        } else if ("PLOT_NOT_OWNED".equals(reason)) {

            code = "PLOT_NOT_OWNED";
            message = "This plot belongs to another user or has no assigned owner.";

        } else if ("PLOT_AREA_EXCEEDS_FARM".equals(reason)) {

            code = "PLOT_AREA_EXCEEDS_FARM";
            message = "The total plot area exceeds the farm area.";

        } else if (exception.getStatusCode().value() == 400) {

            code = "INVALID_REQUEST";
        }

        ApiError error = new ApiError(
                code,
                message,
                List.of()
        );

        return ResponseEntity.status(exception.getStatusCode())
                .body(error);
    }

    // =====================================
    // INVALID REQUEST FORMAT
    // =====================================

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiError> handleInvalidInput() {

        ApiError error = new ApiError(
                "INVALID_REQUEST",
                "Invalid request format or identifier.",
                List.of()
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(error);
    }
}