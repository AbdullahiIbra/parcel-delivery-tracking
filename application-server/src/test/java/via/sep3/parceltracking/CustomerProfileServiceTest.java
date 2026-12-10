package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.UpdateCustomerProfileRequest;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.CustomerProfileService;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CustomerProfileServiceTest {

  private static UpdateCustomerProfileRequest updateRequest() {
    // The editable request contains no account ID or role.
    return new UpdateCustomerProfileRequest(
        "Updated Customer",
        "updated@example.com",
        "",
        "",
        "",
        "",
        ""
    );
  }

  @Test
  void customersReadAndUpdateUsingTheirOwnSessionId() {
    GrpcUserDataClient client = mock(GrpcUserDataClient.class);
    CustomerProfileService service = new CustomerProfileService(client);

    // Different customers must target their own account.
    for (int id : new int[]{10, 20}) {
      CurrentUser customer = new CurrentUser(
          id, "Customer", "customer@example.com", Role.CUSTOMER
      );

      UpdateCustomerProfileRequest input = updateRequest();

      service.get(customer);
      service.update(customer, input);

      verify(client).getCustomerProfile(id);
      verify(client).updateCustomerProfile(id, input);
    }

    verifyNoMoreInteractions(client);
  }

  @Test
  void employeesAndAdministratorsCannotReadOrUpdateCustomerProfiles() {
    GrpcUserDataClient client = mock(GrpcUserDataClient.class);
    CustomerProfileService service = new CustomerProfileService(client);

    for (Role role : new Role[]{Role.EMPLOYEE, Role.ADMINISTRATOR}) {
      CurrentUser user = new CurrentUser(
          30, "Other User", "other@example.com", role
      );

      assertThrows(ForbiddenException.class, () -> service.get(user));
      assertThrows(
          ForbiddenException.class,
          () -> service.update(user, updateRequest())
      );
    }

    // Rejected requests must never reach the data client.
    verifyNoInteractions(client);
  }

  @Test
  void anonymousRequestsCannotReadOrUpdateProfiles() {
    GrpcUserDataClient client = mock(GrpcUserDataClient.class);
    CustomerProfileService service = new CustomerProfileService(client);

    assertThrows(UnauthorizedException.class, () -> service.get(null));
    assertThrows(
        UnauthorizedException.class,
        () -> service.update(null, updateRequest())
    );

    verifyNoInteractions(client);
  }
}