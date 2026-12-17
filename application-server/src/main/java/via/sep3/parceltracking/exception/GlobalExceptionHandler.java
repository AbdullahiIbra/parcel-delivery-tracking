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
    @ExceptionHandler(CenterNotFoundException.class)
    public ProblemDetail handleCenterNotFound(CenterNotFoundException exception) {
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

    @ExceptionHandler(UnauthorizedException.class)
    public ProblemDetail handleUnauthorized(UnauthorizedException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ProblemDetail handleForbidden(ForbiddenException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ProblemDetail handleServiceUnavailable(ServiceUnavailableException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(StatusRuntimeException.class)
    public ProblemDetail handleGrpcError(StatusRuntimeException exception) {
        String desc = exception.getStatus().getDescription();
        return switch (exception.getStatus().getCode()) {
            case INVALID_ARGUMENT ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.BAD_REQUEST,
                    desc != null && !desc.isBlank() ? desc : "Invalid request data");
            case NOT_FOUND ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.NOT_FOUND,
                    desc != null && !desc.isBlank() ? desc : "Account not found");
            case UNAUTHENTICATED ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED,
                    desc != null && !desc.isBlank() ? desc : "Invalid email or password");
            case FAILED_PRECONDITION ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.CONFLICT,
                    desc != null && !desc.isBlank() ? desc : "Action conflicts with current state");
            case ALREADY_EXISTS ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.CONFLICT,
                    desc != null && !desc.isBlank() ? desc : "Email is already registered");
            default ->
                ProblemDetail.forStatusAndDetail(
                    HttpStatus.BAD_GATEWAY,
                    "Data server unavailable: " + exception.getStatus().getCode());
        };
    }

    // Return the same ProblemDetail format used by other REST errors.
    @ExceptionHandler(CustomerProfileNotFoundException.class)
    public ProblemDetail handleProfileNotFound(
        CustomerProfileNotFoundException exception) {

        return ProblemDetail.forStatusAndDetail(
            HttpStatus.NOT_FOUND,
            exception.getMessage()
        );
    }
}