package tn.aquawise.waterdemand.weekly;

import org.springframework.http.HttpStatus;

import java.util.List;

final class WeeklyPlanException extends RuntimeException {
    final HttpStatus status;
    final WeeklyPlan.Error error;

    WeeklyPlanException(HttpStatus status, String code, String message, List<String> missing) {
        super(message);
        this.status = status;
        this.error = new WeeklyPlan.Error(code, message, List.copyOf(missing));
    }

    WeeklyPlanException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }
}
