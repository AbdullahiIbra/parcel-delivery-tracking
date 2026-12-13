package via.sep3.parceltracking.dto;

public record AdminAccountRecord(
    int id,
    String fullName,
    String email,
    String role,
    String accountStatus,
    String phoneNumber,
    String contactStreet,
    String contactPostalCode,
    String contactCity,
    String contactCountry) {
}