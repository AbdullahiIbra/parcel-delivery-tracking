package via.sep3.parceltracking.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.UpdateStatusRequest;
import via.sep3.parceltracking.service.ShipmentService;

import java.net.URI;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {

    private final ShipmentService service;
    private final int test;

    public ShipmentController(ShipmentService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ShipmentResponse> create(
            @Valid @RequestBody CreateShipmentRequest input) {
        ShipmentResponse result = service.create(input);

        return ResponseEntity
                .created(URI.create("/api/shipments/" + result.trackingNumber()))
                .body(result);
    }

    @GetMapping("/{trackingNumber}")
    public ShipmentResponse get(@PathVariable String trackingNumber) {
        return service.findById(trackingNumber);
    }

    @PatchMapping("/{trackingNumber}/status")
    public ShipmentResponse update(
            @PathVariable String trackingNumber,
            @Valid @RequestBody UpdateStatusRequest input) {
        return service.updateStatus(trackingNumber, input.status());
    }
}
