package tn.aquawise.waterdemand.weekly;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = WeeklyPlanController.class)
class WeeklyPlanErrors {
    @ExceptionHandler(WeeklyPlanException.class)
    ResponseEntity<WeeklyPlan.Error> weeklyFailure(WeeklyPlanException error) {
        var response = ResponseEntity.status(error.status);
        if (error.status == HttpStatus.UNAUTHORIZED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.body(error.error);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<WeeklyPlan.Error> invalidRequest() {
        return ResponseEntity.badRequest().body(new WeeklyPlan.Error("INVALID_WEEK_REQUEST",
                "Use UUID identifiers, an ISO start date and a day count from 1 to 7.", List.of()));
    }
}
