package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateShipmentRequest(
        @NotBlank String sender,
        @NotBlank String recipient) {
}
