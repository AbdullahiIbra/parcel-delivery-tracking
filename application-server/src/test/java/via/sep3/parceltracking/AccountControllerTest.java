package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import via.sep3.parceltracking.controller.AccountController;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;
import via.sep3.parceltracking.service.AccountService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AccountControllerTest {

  @Test
  void registerReturnsCreated() {
    AccountService service = mock(AccountService.class);
    RegisterCustomerRequest request = new RegisterCustomerRequest(
        "Alex Jensen",
        "alex@example.com",
        "Password123");

    AccountResponse account = new AccountResponse(
        1,
        "Alex Jensen",
        "alex@example.com",
        "Customer");

    when(service.register(request)).thenReturn(account);

    AccountController controller = new AccountController(service);

    var response = controller.register(request);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(account, response.getBody());
  }
}