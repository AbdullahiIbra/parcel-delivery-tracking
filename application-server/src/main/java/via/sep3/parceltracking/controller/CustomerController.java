package via.sep3.parceltracking.controller;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.CustomerLookupResponse;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

  private final GrpcUserDataClient client;

  public CustomerController(GrpcUserDataClient client) {
    this.client = client;
  }

  @GetMapping("/lookup")
  @RequireRoles(Role.EMPLOYEE)
  public CustomerLookupResponse lookup(@RequestParam String email) {
    try {
      var customer = client.findActiveCustomerByEmail(email);

      return new CustomerLookupResponse(
          customer.id(),
          customer.fullName(),
          customer.email()
      );

    } catch (StatusRuntimeException exception) {
      if (exception.getStatus().getCode() == Status.Code.NOT_FOUND) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Customer not found");
      }
      if (exception.getStatus().getCode() == Status.Code.INVALID_ARGUMENT) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Invalid email");
      }

      throw exception;
    }
  }
}