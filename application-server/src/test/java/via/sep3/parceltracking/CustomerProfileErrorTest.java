package via.sep3.parceltracking;

import io.grpc.Status;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.controller.CustomerProfileController;
import via.sep3.parceltracking.exception.GlobalExceptionHandler;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.CustomerProfileService;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CustomerProfileErrorTest {

  @Test
  void missingProfileReturns404ProblemDetail() throws Exception {
    GrpcUserDataClient client = mock(GrpcUserDataClient.class);

    // Simulate C# reporting that the active customer no longer exists.
    when(client.getCustomerProfile(10))
        .thenThrow(Status.NOT_FOUND.asRuntimeException());

    CustomerProfileService service = new CustomerProfileService(client);

    // Exercise the controller, service error mapping and global handler.
    MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new CustomerProfileController(service))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    CurrentUser customer = new CurrentUser(
        10,
        "Test Customer",
        "customer@example.com",
        Role.CUSTOMER
    );

    mvc.perform(get("/api/profile")
            // Stand in for identity supplied by the session filter.
            .requestAttr(
                SessionAuthFilter.CURRENT_USER_ATTR,
                customer))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(
            MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.detail").value(
            "Active customer profile not found"));

    verify(client).getCustomerProfile(10);
  }
}