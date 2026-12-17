package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import via.sep3.parceltracking.client.GrpcNotificationDataClient;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.CustomerNotificationService;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CustomerNotificationServiceTest {

  @Test
  void eachCustomerOnlyQueriesTheirOwnInbox() {
    GrpcNotificationDataClient client = mock(GrpcNotificationDataClient.class);
    CustomerNotificationService service = new CustomerNotificationService(client);

    // Two different customers → each request uses that customer's own session ID
    for (int id : new int[]{10, 20}) {
      service.findMyNotifications(new CurrentUser(id, "Customer", "c@example.com", Role.CUSTOMER));
      verify(client).listCustomerNotifications(id);
    }
    verifyNoMoreInteractions(client);
  }

  @Test
  void employeesAdminsAndAnonymousCannotReadInboxes() {
    GrpcNotificationDataClient client = mock(GrpcNotificationDataClient.class);
    CustomerNotificationService service = new CustomerNotificationService(client);

    for (Role role : new Role[]{Role.EMPLOYEE, Role.ADMINISTRATOR}) {
      CurrentUser user = new CurrentUser(30, "Staff", "s@example.com", role);
      assertThrows(ForbiddenException.class, () -> service.findMyNotifications(user));
    }
    assertThrows(UnauthorizedException.class, () -> service.findMyNotifications(null));

    // Rejected requests never reach the data server
    verifyNoInteractions(client);
  }
}
