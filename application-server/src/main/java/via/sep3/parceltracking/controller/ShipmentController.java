package via.sep3.parceltracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.RecordMovementRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.StatusHistoryEntryDto;
import via.sep3.parceltracking.dto.UpdateStatusRequest;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.ShipmentService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/shipments")
@Tag(name = "Shipments", description = "Calls gRPC shipment.ShipmentService. "
        + "Protected by SessionAuthFilter (Authorization: Bearer <token>), role guards, and customer ownership checks. "
        + "Each gRPC call has a 5 second deadline, with no application retries.")
@ApiResponse(responseCode = "401", description = "Missing, invalid, expired, or revoked session token", content =
        @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Authenticated user lacks required role or does not own the shipment", content =
        @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "502", description = "Downstream failure or timeout. Detail: `Data server unavailable: {gRPC code}`. "
        + "A write may already have been saved.", content =
        @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "503", description = "Authentication service unavailable (fail closed)", content =
        @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class ShipmentController {

    private final ShipmentService service;

    public ShipmentController(ShipmentService service) {
        this.service = service;
    }

    @PostMapping
    @RequireRoles(Role.EMPLOYEE)
    @Operation(summary = "Create a shipment", description = "Required role: Employee. Calls gRPC CreateShipment. "
            + "Returns a generated tracking number, Registered status, creation time, and initial history.")
    @ApiResponse(responseCode = "201", description = "Shipment saved", headers =
            @Header(name = "Location", description = "Relative URL /api/shipments/{trackingNumber}",
                    schema = @Schema(type = "string")), content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ShipmentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Missing or malformed body, blank sender/recipient, or gRPC INVALID_ARGUMENT",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ShipmentResponse> create(
            @Valid @RequestBody CreateShipmentRequest input) {
        ShipmentResponse result = service.create(input);

        return ResponseEntity
                .created(URI.create("/api/shipments/" + result.trackingNumber()))
                .body(result);
    }

    @GetMapping
    @RequireRoles({Role.EMPLOYEE, Role.ADMINISTRATOR})
    @Operation(summary = "Lookup shipments",
            description = "Required roles: Employee or Administrator. Returns shipments newest first with optional text and status filters.")
    @ApiResponse(responseCode = "200", description = "Matching shipments returned")
    @ApiResponse(responseCode = "400", description = "Invalid status filter",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<ShipmentResponse> search(
            @Parameter(description = "Optional case-insensitive match on tracking number, sender, recipient, or parcel description")
            @RequestParam(required = false) String query,
            @Parameter(description = "Optional exact status filter: Registered, In Transit, Out for Delivery, or Delivered")
            @RequestParam(required = false) String status) {
        return service.search(query, status);
    }

    @GetMapping("/my")
    @RequireRoles(Role.CUSTOMER)
    @Operation(summary = "List authenticated customer's shipments",
            description = "Required role: Customer. Returns only shipments associated with the logged-in customer (newest first).")
    @ApiResponse(responseCode = "200", description = "Customer's shipments returned (empty list if none)")
    public List<ShipmentResponse> myShipments(HttpServletRequest request) {
        CurrentUser currentUser = (CurrentUser) request.getAttribute(SessionAuthFilter.CURRENT_USER_ATTR);
        return service.findMyShipments(currentUser);
    }

    @GetMapping("/{trackingNumber}")
    @RequireRoles({Role.CUSTOMER, Role.EMPLOYEE, Role.ADMINISTRATOR})
    @Operation(summary = "Find a shipment by tracking number",
            description = "Required roles: Customer (owner only), Employee, or Administrator. Calls gRPC GetShipment and returns parcel details with ordered history.")
    @ApiResponse(responseCode = "200", description = "Shipment found", content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ShipmentResponse.class)))
    @ApiResponse(responseCode = "404", description = "Shipment not found (gRPC NOT_FOUND)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ShipmentResponse get(
            @Parameter(description = "Exact tracking number; no trimming or format validation")
            @PathVariable String trackingNumber,
            HttpServletRequest request) {
        CurrentUser currentUser = (CurrentUser) request.getAttribute(SessionAuthFilter.CURRENT_USER_ATTR);
        return service.findById(trackingNumber, currentUser);
    }

    @GetMapping("/{trackingNumber}/history")
    @RequireRoles({Role.CUSTOMER, Role.EMPLOYEE, Role.ADMINISTRATOR})
    @Operation(summary = "Get ordered timestamped status history for a shipment",
            description = "Required roles: Customer (owner only), Employee, or Administrator.")
    @ApiResponse(responseCode = "200", description = "Ordered status history returned")
    @ApiResponse(responseCode = "404", description = "Shipment not found (gRPC NOT_FOUND)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public List<StatusHistoryEntryDto> getHistory(
            @Parameter(description = "Exact tracking number; no trimming or format validation")
            @PathVariable String trackingNumber,
            HttpServletRequest request) {
        CurrentUser currentUser = (CurrentUser) request.getAttribute(SessionAuthFilter.CURRENT_USER_ATTR);
        return service.findHistoryById(trackingNumber, currentUser);
    }

    @PostMapping("/{trackingNumber}/movements")
    @RequireRoles(Role.EMPLOYEE)
    @Operation(summary = "Record a shipment arrival or departure",
            description = "Required role: Employee. Calls gRPC RecordMovement")
    @ApiResponse(responseCode = "200", description = "Updated shipment with its current center and movement history",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ShipmentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid input or an unknown or inactive center",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Shipment not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The shipment's status or current center does not allow this movement",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ShipmentResponse recordMovement(@PathVariable String trackingNumber,
                                           @Valid @RequestBody RecordMovementRequest input) {
        return service.recordMovement(trackingNumber, input);
    }

    @PatchMapping("/{trackingNumber}/status")
    @RequireRoles(Role.EMPLOYEE)
    @Operation(summary = "Update a shipment status", description = "Required role: Employee. "
            + "Calls gRPC GetShipment, then UpdateShipmentStatus (5 seconds each). Only the next status is allowed: "
            + "Registered -> In Transit -> Out for Delivery -> Delivered.")
    @ApiResponse(responseCode = "200", description = "Updated shipment", content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ShipmentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Missing or malformed body, blank status, or gRPC INVALID_ARGUMENT",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Shipment not found (gRPC NOT_FOUND); lookup precedes the transition check",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Status is not the next allowed value",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ShipmentResponse update(
            @Parameter(description = "Exact tracking number; no trimming or format validation")
            @PathVariable String trackingNumber,
            @Valid @RequestBody UpdateStatusRequest input) {
        return service.updateStatus(trackingNumber, input.status());
    }
}