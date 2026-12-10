package via.sep3.parceltracking.dto;

// Profile information only; never return passwords or password hashes.
public record CustomerProfileResponse(
    int id,
    String fullName,
    String email,
    String phoneNumber,
    String contactStreet,
    String contactPostalCode,
    String contactCity,
    String contactCountry
) {
}