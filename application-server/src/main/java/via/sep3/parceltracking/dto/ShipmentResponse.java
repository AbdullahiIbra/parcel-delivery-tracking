package via.sep3.parceltracking.dto;

public record ShipmentResponse(
        String trackingNumber,
        String sender,
        String recipient,
        String status,
        String createdAt) {
}
