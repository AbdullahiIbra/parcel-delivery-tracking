package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEmployeeRequest(
    @NotBlank @Size(max = 100) String fullName,
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank String password,
    @Size(max = 40) String phoneNumber,
    @Size(max = 150) String contactStreet,
    @Size(max = 20) String contactPostalCode,
    @Size(max = 80) String contactCity,
    @Size(max = 80) String contactCountry) {
}