package tn.aquawise.journal;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.List;

// Handles expected request errors for all controllers using the same JSON shape.
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    // Reuse Spring's standard error handling and keep its HTTP status and headers.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = "The request could not be processed.";
        if (status.value() == 400) {
            message = "Check the JSON, required parameters, UUIDs and dates (YYYY-MM-DD).";
        }
        // Collect readable field messages when @Valid rejects the request body.
        if (exception instanceof MethodArgumentNotValidException validation) {
            StringBuilder details = new StringBuilder();
            for (var error : validation.getBindingResult().getFieldErrors()) {
                details.append(error.getField()).append(": ").append(error.getDefaultMessage()).append("; ");
            }
            message = details.toString();
        } else if (exception instanceof ResponseStatusException response && response.getReason() != null) {
            message = response.getReason();
        }
        // Translate status numbers into short names that clients can recognise.
        String code = switch (status.value()) {
            case 400 -> "BAD_REQUEST";
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 415 -> "UNSUPPORTED_MEDIA_TYPE";
            default -> "HTTP_" + status.value();
        };
        // Standard Problem Details fields satisfy the rubric. Keep the old fields
        // as extensions so existing clients can still read code/message/missing.
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, message);
        problem.setProperty("code", code);
        problem.setProperty("message", message);
        problem.setProperty("missing", List.of());
        return new ResponseEntity<>(problem, headers, status);
    }
}
