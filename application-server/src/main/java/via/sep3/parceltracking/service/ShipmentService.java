package via.sep3.parceltracking.service;

import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;

public interface ShipmentService {

    ShipmentResponse create(CreateShipmentRequest request);

    ShipmentResponse findById(String trackingNumber);

    ShipmentResponse updateStatus(String trackingNumber, String status);
}
