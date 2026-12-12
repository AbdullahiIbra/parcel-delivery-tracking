package via.sep3.parceltracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.NotificationResponse;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.CustomerNotificationService;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Customer inbox. Calls gRPC notification.NotificationService"
+ "with a 5 second deadline and no retries. Notifications are created by the RabbitMQ consumer in C#.")
public class CustomerNotificationController
{
  private final CustomerNotificationService service;

  public CustomerNotificationController(CustomerNotificationService service)
  {
    this.service = service;
  }

  @GetMapping   // = GET /api/notifications
  @RequireRoles(Role.CUSTOMER)
  @Operation(summary = "List the signed-in customer's notifications",
      description = "Required role: Customer. The customer ID comes from the session, so a customer "
          + "only ever sees their own notifications. Newest first; empty list if none.")
  @ApiResponse(responseCode = "200", description = "Notifications returned (empty list if none)")
  @ApiResponse(responseCode = "401", description = "Missing, invalid, expired, or revoked session token", content =
      @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Authenticated user is not a customer", content =
      @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "502", description = "Downstream failure or timeout", content =
      @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  public List<NotificationResponse> myNotifications(HttpServletRequest request) {
    CurrentUser currentUser = (CurrentUser) request.getAttribute(
        SessionAuthFilter.CURRENT_USER_ATTR);
    return service.findMyNotifications(currentUser);
  }
}
