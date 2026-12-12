package via.sep3.parceltracking.service;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.CustomerProfileResponse;
import via.sep3.parceltracking.dto.UpdateCustomerProfileRequest;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.exception.CustomerProfileNotFoundException;

@Service
public class CustomerProfileService {

  private final GrpcUserDataClient client;

  public CustomerProfileService(GrpcUserDataClient client) {
    this.client = client;
  }

  public CustomerProfileResponse get(CurrentUser currentUser) {
    SessionAuthFilter.requireRole(currentUser, Role.CUSTOMER);

    try {
      return client.getCustomerProfile(currentUser.id());
    } catch (StatusRuntimeException exception) {
      throw mapProfileError(exception);
    }
  }

  public CustomerProfileResponse update(
      CurrentUser currentUser,
      UpdateCustomerProfileRequest request) {

    SessionAuthFilter.requireRole(currentUser, Role.CUSTOMER);

    try {
      return client.updateCustomerProfile(currentUser.id(), request);
    } catch (StatusRuntimeException exception) {
      throw mapProfileError(exception);
    }
  }

  private static RuntimeException mapProfileError(
      StatusRuntimeException exception) {

    if (exception.getStatus().getCode() == Status.Code.NOT_FOUND) {
      return new CustomerProfileNotFoundException();
    }

    // Existing global handling maps invalid input to 400,
    // duplicate email to 409 and downstream failures to 502.
    return exception;
  }
}