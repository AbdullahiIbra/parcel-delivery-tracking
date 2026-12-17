package via.sep3.parceltracking;

import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.GlobalExceptionHandler;
import via.sep3.parceltracking.exception.ServiceUnavailableException;
import via.sep3.parceltracking.exception.UnauthorizedException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountGrpcErrorTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void duplicateEmailReturns409() {
        ProblemDetail response = handler.handleGrpcError(Status.ALREADY_EXISTS.asRuntimeException());
        assertEquals(HttpStatus.CONFLICT.value(), response.getStatus());
        assertEquals("Email is already registered", response.getDetail());
    }

    @Test
    void unauthenticatedReturns401WithGenericMessage() {
        ProblemDetail response = handler.handleGrpcError(Status.UNAUTHENTICATED.asRuntimeException());
        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());
        assertEquals("Invalid email or password", response.getDetail());
    }

    @Test
    void securityExceptionsMapToExpectedStatuses() {
        assertEquals(401, handler.handleUnauthorized(new UnauthorizedException("Auth required")).getStatus());
        assertEquals(403, handler.handleForbidden(new ForbiddenException("Denied")).getStatus());
        assertEquals(503, handler.handleServiceUnavailable(new ServiceUnavailableException("Down")).getStatus());
    }
}