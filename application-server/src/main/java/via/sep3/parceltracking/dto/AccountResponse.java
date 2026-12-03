package via.sep3.parceltracking.dto;

public record AccountResponse(
    int id,
    String fullName,
    String email,
    String role) {
}