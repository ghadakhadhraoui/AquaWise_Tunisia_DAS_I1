package tn.aquawise.waterdemand.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tn.aquawise.waterdemand.controller.SeasonalEstimateController;
import tn.aquawise.waterdemand.dto.response.ApiError;

import java.util.List;

/**
 * Errors of the public seasonal endpoints in the team format {code, message, missing}.
 * The internal endpoint of MS5 is another controller: it keeps the Spring ProblemDetail format.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = SeasonalEstimateController.class)
public class SeasonalEstimateExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> businessError(ApiException error) {
        return answer(error.getStatus(), error.getError());
    }

    @ExceptionHandler(SeasonDataException.class)
    ResponseEntity<ApiError> calculationNotPossible(SeasonDataException error) {
        return answer(error.getStatusCode(), new ApiError(error.code(), error.getReason(), error.missing()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<ApiError> invalidRequest() {
        return answer(HttpStatus.BAD_REQUEST, new ApiError("INVALID_SEASON_REQUEST",
                "Use UUID identifiers, a month like 2027-07 and a whole number of months from 1 to 12.", List.of()));
    }

    private static ResponseEntity<ApiError> answer(HttpStatusCode status, ApiError error) {
        var response = ResponseEntity.status(status);
        if (status.value() == HttpStatus.UNAUTHORIZED.value()) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.body(error);
    }
}
