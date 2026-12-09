package via.sep3.parceltracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.DistributionCenterDto;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.ShipmentService;

import java.util.List;

@RestController
public class DistributionCenterController {

    private final ShipmentService service;

    public DistributionCenterController(ShipmentService service) {
        this.service = service;
    }

    @GetMapping("/api/distribution-centers")
    @RequireRoles(Role.EMPLOYEE)
    @Operation(summary = "List active distribution centers for shipment movements")
    public List<DistributionCenterDto> listActiveCenters() {
        return service.listActiveCenters();
    }
}
