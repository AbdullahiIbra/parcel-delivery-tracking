package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.NotBlank;

public record RegisterCustomerRequest(
    @NotBlank String fullName,
    @NotBlank String email,
    @NotBlank String password) {
}