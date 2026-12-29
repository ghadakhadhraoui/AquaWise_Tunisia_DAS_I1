package tn.aquawise.waterdemand.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tn.aquawise.waterdemand.controller.WeeklyPlanController;
import tn.aquawise.waterdemand.dto.response.ApiError;

import java.util.List;

/**
 * Turns errors of the weekly plan endpoints into the team JSON format {code, message, missing}.
 * The other endpoints keep the Spring "ProblemDetail" format (the front end reads its "detail").
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = WeeklyPlanController.class)
public class WeeklyPlanExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> businessError(ApiException error) {
        var response = ResponseEntity.status(error.getStatus());
        if (error.getStatus() == HttpStatus.UNAUTHORIZED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.body(error.getError());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiError> invalidRequest() {
        return ResponseEntity.badRequest().body(new ApiError("INVALID_WEEK_REQUEST",
                "Use UUID identifiers, an ISO start date and a day count from 1 to 7.", List.of()));
    }
}
