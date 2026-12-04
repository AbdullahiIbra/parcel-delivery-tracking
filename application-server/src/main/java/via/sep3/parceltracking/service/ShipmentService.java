package via.sep3.parceltracking.service;

import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.StatusHistoryEntryDto;
import via.sep3.parceltracking.security.CurrentUser;

import java.util.List;

public interface ShipmentService {

    ShipmentResponse create(CreateShipmentRequest request);

    ShipmentResponse findById(String trackingNumber, CurrentUser currentUser);

    List<StatusHistoryEntryDto> findHistoryById(String trackingNumber, CurrentUser currentUser);

    List<ShipmentResponse> findMyShipments(CurrentUser currentUser);

    List<ShipmentResponse> search(String query, String status);

    ShipmentResponse updateStatus(String trackingNumber, String status);
}