package via.sep3.parceltracking.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record ShipmentResponse(
        @Schema(description = "Server-generated tracking number: 32 lowercase hexadecimal characters",
                example = "5dbed9a807ce43e1aa97317914488d2e", requiredMode = Schema.RequiredMode.REQUIRED)
        String trackingNumber,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String sender,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String recipient,
        @Schema(allowableValues = {"Registered", "In Transit", "Out for Delivery", "Delivered"},
                requiredMode = Schema.RequiredMode.REQUIRED)
        String status,
        @Schema(description = "Shipment creation time in UTC",
                format = "date-time", example = "2026-11-12T10:00:00.0000000Z", requiredMode = Schema.RequiredMode.REQUIRED)
        String createdAt,
        Integer customerId,
        ContactDetailsDto senderContact,
        ContactDetailsDto recipientContact,
        String parcelDescription,
        Double weight,
        Double lengthCm,
        Double widthCm,
        Double heightCm,
        Integer currentCenterId,
        @Schema(description = "Chronologically ordered status history from oldest to latest",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<StatusHistoryEntryDto> history) {
}