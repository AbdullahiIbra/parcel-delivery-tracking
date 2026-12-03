package via.sep3.parceltracking.dto;

public record UserRecord(
    int id,
    String fullName,
    String email,
    String role) {
}