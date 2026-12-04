package via.sep3.parceltracking.dto;

public record ContactDetailsDto(
        String streetAddress,
        String postalCode,
        String city,
        String country,
        String email,
        String phoneNumber) {
}