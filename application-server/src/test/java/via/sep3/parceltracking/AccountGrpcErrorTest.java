package via.sep3.parceltracking;

import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import via.sep3.parceltracking.exception.GlobalExceptionHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountGrpcErrorTest {

  @Test
  void duplicateEmailReturns409() {

    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    ProblemDetail response = handler.handleGrpcError(
        Status.ALREADY_EXISTS.asRuntimeException());

    assertEquals(HttpStatus.CONFLICT.value(), response.getStatus());
    assertEquals("Email is already registered", response.getDetail());}
}