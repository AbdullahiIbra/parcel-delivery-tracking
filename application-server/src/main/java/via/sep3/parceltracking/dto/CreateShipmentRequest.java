package via.sep3.parceltracking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateShipmentRequest(

    @Schema(description = "Sender name", example = "John Smith")
    @NotBlank
    String sender,

    @Schema(description = "Recipient name", example = "Jane Smith")
    @NotBlank
    String recipient,

    @NotNull
    @Positive
    Integer customerId,

    @NotNull
    @Valid
    ContactDetailsDto senderContact,

    @NotNull
    @Valid
    ContactDetailsDto recipientContact,

    @NotBlank
    String parcelDescription,

    @NotNull
    @Positive
    Double weight,

    @Positive
    Double lengthCm,

    @Positive
    Double widthCm,

    @Positive
    Double heightCm

) {
        @AssertTrue(message = "All three dimensions must be provided together")
        public boolean isDimensionsValid() {
                boolean allMissing =
                    lengthCm == null &&
                        widthCm == null &&
                        heightCm == null;

                boolean allProvided =
                    lengthCm != null &&
                        widthCm != null &&
                        heightCm != null;

                return allMissing || allProvided;
        }
}