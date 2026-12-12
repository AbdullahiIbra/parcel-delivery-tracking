package via.sep3.parceltracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import via.sep3.parceltracking.dto.DistributionCenterDto;
import via.sep3.parceltracking.dto.SetCenterActiveRequest;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.ShipmentService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/distribution-centers")   // same /api/admin/... pattern as AdminSessionController
@RequireRoles(Role.ADMINISTRATOR)   // on the class = every endpoint here is admin-only
@Tag(name = "Admin distribution centers", description = "Required role: Administrator. "
    + "Calls gRPC shipment.ShipmentService with a 5 second deadline and no retries.")
// Class-level responses apply to every endpoint in this controller
@ApiResponse(responseCode = "401", description = "Missing, invalid, expired, or revoked session token", content =
@Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Authenticated user is not an administrator", content =
@Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "502", description = "Downstream failure or timeout. Detail: `Data server unavailable: {gRPC code}`", content =
@Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class AdminDistributionCenterController {

  private final ShipmentService service;

  public AdminDistributionCenterController(ShipmentService service) {
    this.service = service;
  }

  @GetMapping   // = GET /api/admin/distribution-centers
  @Operation(summary = "List all distribution centers",
      description = "Calls gRPC ListAllCenters. Returns active and inactive centers in ID order.")
  @ApiResponse(responseCode = "200", description = "All centers returned with their active state")
  public List<DistributionCenterDto> listAllCenters() {
    return service.listAllCenters();
  }

  @PatchMapping("/{centerId}")   // = PATCH /api/admin/distribution-centers/5
  @Operation(summary = "Activate or deactivate a distribution center",
      description = "Calls gRPC SetCenterActive. Body {\"active\": true} or {\"active\": false}. "
          + "Setting the state a center already has returns it unchanged. "
          + "Inactive centers disappear from the employee center list and reject new movements.")
  @ApiResponse(responseCode = "200", description = "Center with its new state", content =
  @Content(mediaType = "application/json", schema = @Schema(implementation = DistributionCenterDto.class)))
  @ApiResponse(responseCode = "400", description = "Missing or malformed body, or center ID is not positive", content =
  @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "Distribution center not found", content =
  @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "Cannot deactivate: shipments are currently at this center", content =
  @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
  public DistributionCenterDto setCenterActive(
      @PathVariable int centerId,                            // the {centerId} part of the URL
      @Valid @RequestBody SetCenterActiveRequest input) {    // @Valid runs @NotNull
    return service.setCenterActive(centerId, input.active());
  }
}