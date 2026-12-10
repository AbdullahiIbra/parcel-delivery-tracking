package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// No user ID: Java obtains it from the authenticated session.
// No role, account status or password fields are accepted here.
public record UpdateCustomerProfileRequest(
    @NotBlank @Size(max = 100)
    String fullName,

    @NotBlank @Email @Size(max = 255)
    String email,

    String phoneNumber,
    String contactStreet,
    String contactPostalCode,
    String contactCity,
    String contactCountry
) {
}