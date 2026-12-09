package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ContactDetailsDto(

    @NotBlank
    String streetAddress,

    @NotBlank
    String postalCode,

    @NotBlank
    String city,

    @NotBlank
    String country,

    @Email
    String email,

    String phoneNumber
) {
}