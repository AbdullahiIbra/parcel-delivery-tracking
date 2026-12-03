package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.*;
import via.sep3.parceltracking.service.AuthServiceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AuthServiceImplTest {

  @Test
  void registerCustomer() {

    GrpcUserDataClient client = mock(GrpcUserDataClient.class);

    NewUser newUser = new NewUser(
        "Alex Jensen",
        "alex@example.com",
        "Password123");

    UserRecord user = new UserRecord(
        1, "Alex Jensen", "alex@example.com", "Customer");

    when(client.create(newUser)).thenReturn(user);

    AuthServiceImpl service = new AuthServiceImpl(client);

    AccountResponse result = service.register(
        new RegisterCustomerRequest(
            "Alex Jensen",
            "alex@example.com",
            "Password123")
    );

    assertEquals(1, result.id());
    assertEquals("Customer", result.role());

    verify(client).create(newUser);
  }
}