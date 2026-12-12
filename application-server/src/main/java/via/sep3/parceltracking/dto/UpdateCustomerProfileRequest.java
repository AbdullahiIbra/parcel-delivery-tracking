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

    @Size(max = 30)
    String phoneNumber,

    @Size(max = 200)
    String contactStreet,

    @Size(max = 20)
    String contactPostalCode,

    @Size(max = 100)
    String contactCity,

    @Size(max = 100)
    String contactCountry
) {
}