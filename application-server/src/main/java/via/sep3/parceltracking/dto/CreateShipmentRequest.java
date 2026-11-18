package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

public record CreateShipmentRequest(
        @Schema(description = "Nonblank sender text; surrounding whitespace is trimmed",
                example = "Sender name", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String sender,
        @Schema(description = "Nonblank recipient text; surrounding whitespace is trimmed",
                example = "Recipient name", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String recipient) {
}
