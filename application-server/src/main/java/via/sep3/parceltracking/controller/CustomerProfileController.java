package via.sep3.parceltracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.CustomerProfileResponse;
import via.sep3.parceltracking.dto.UpdateCustomerProfileRequest;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.CustomerProfileService;

@RestController
@RequestMapping("/api/profile")
@Tag(
    name = "Customer profile",
    description = "Customers view and edit their own profile. "
        + "Requires an Authorization: Bearer session token."
)
// These error responses apply to both profile endpoints.
@ApiResponse(
    responseCode = "401",
    description = "Missing, invalid, expired or revoked session",
    content = @Content(
        mediaType = "application/problem+json",
        schema = @Schema(implementation = ProblemDetail.class)
    )
)
@ApiResponse(
    responseCode = "403",
    description = "Authenticated user is not a Customer",
    content = @Content(
        mediaType = "application/problem+json",
        schema = @Schema(implementation = ProblemDetail.class)
    )
)
@ApiResponse(
    responseCode = "404",
    description = "Active customer profile not found",
    content = @Content(
        mediaType = "application/problem+json",
        schema = @Schema(implementation = ProblemDetail.class)
    )
)
@ApiResponse(
    responseCode = "502",
    description = "Profile data service failed or timed out. "
        + "An update may already have been saved.",
    content = @Content(
        mediaType = "application/problem+json",
        schema = @Schema(implementation = ProblemDetail.class)
    )
)
@ApiResponse(
    responseCode = "503",
    description = "Session validation service unavailable",
    content = @Content(
        mediaType = "application/problem+json",
        schema = @Schema(implementation = ProblemDetail.class)
    )
)
public class CustomerProfileController {

  private final CustomerProfileService service;

  public CustomerProfileController(CustomerProfileService service) {
    this.service = service;
  }

  @GetMapping
  @RequireRoles(Role.CUSTOMER)
  @Operation(
      summary = "View my profile",
      description = "Required role: Customer. The account ID comes "
          + "from the validated session, not a request parameter."
  )
  @ApiResponse(
      responseCode = "200",
      description = "Saved customer profile",
      content = @Content(
          mediaType = "application/json",
          schema = @Schema(implementation = CustomerProfileResponse.class)
      )
  )
  public CustomerProfileResponse get(HttpServletRequest request) {
    return service.get(currentUser(request));
  }

  @PutMapping
  @RequireRoles(Role.CUSTOMER)
  @Operation(
      summary = "Update my profile",
      description = "Required role: Customer. Replaces editable profile "
          + "fields for the session's account. Empty optional fields "
          + "clear their saved values. Password, role, account status "
          + "and existing shipment snapshots are unchanged."
  )
  @ApiResponse(
      responseCode = "200",
      description = "Profile saved; normalized values returned",
      content = @Content(
          mediaType = "application/json",
          schema = @Schema(implementation = CustomerProfileResponse.class)
      )
  )
  @ApiResponse(
      responseCode = "400",
      description = "Invalid profile fields or malformed request",
      content = @Content(
          mediaType = "application/problem+json",
          schema = @Schema(implementation = ProblemDetail.class)
      )
  )
  @ApiResponse(
      responseCode = "409",
      description = "Email is already registered",
      content = @Content(
          mediaType = "application/problem+json",
          schema = @Schema(implementation = ProblemDetail.class)
      )
  )
  public CustomerProfileResponse update(
      @Valid @RequestBody UpdateCustomerProfileRequest input,
      HttpServletRequest request) {

    return service.update(currentUser(request), input);
  }

  private static CurrentUser currentUser(HttpServletRequest request) {
    return (CurrentUser) request.getAttribute(
        SessionAuthFilter.CURRENT_USER_ATTR
    );
  }
}