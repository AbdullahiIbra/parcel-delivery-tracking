package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

public record UpdateStatusRequest(
        @Schema(description = "Only the next status is allowed; use the exact spelling shown",
                allowableValues = {"Registered", "In Transit", "Out for Delivery", "Delivered"},
                example = "In Transit", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String status) {
}
