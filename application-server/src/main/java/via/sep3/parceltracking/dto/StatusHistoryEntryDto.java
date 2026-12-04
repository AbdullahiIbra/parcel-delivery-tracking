package via.sep3.parceltracking.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record StatusHistoryEntryDto(
        @Schema(allowableValues = {"Registered", "In Transit", "Out for Delivery", "Delivered"},
                requiredMode = Schema.RequiredMode.REQUIRED)
        String status,
        @Schema(description = "Status change time in UTC",
                format = "date-time", example = "2026-11-12T10:00:00.0000000Z", requiredMode = Schema.RequiredMode.REQUIRED)
        String timestamp) {
}