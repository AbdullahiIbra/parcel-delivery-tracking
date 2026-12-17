package via.sep3.parceltracking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record RecordMovementRequest(
        @Schema(allowableValues = {"Arrival", "Departure"}) @NotBlank String movementType,
        @Positive int centerId) {
}
