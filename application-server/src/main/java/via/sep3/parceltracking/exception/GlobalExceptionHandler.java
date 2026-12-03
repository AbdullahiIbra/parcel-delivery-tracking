package via.sep3.parceltracking.exception;

import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ShipmentNotFoundException.class)
    public ProblemDetail handleNotFound(ShipmentNotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(InvalidTransitionException.class)
    public ProblemDetail handleInvalidTransition(InvalidTransitionException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleInvalidInput(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(StatusRuntimeException.class)
    public ProblemDetail handleGrpcError(StatusRuntimeException exception) {

        return switch (exception.getStatus().getCode()) {
            case INVALID_ARGUMENT ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.BAD_REQUEST,
                    "Invalid request data");
            case ALREADY_EXISTS ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.CONFLICT,
                    "Email is already registered");
            default ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.BAD_GATEWAY,
                    "Data server unavailable: " + exception.getStatus().getCode());
        };
    }
}
