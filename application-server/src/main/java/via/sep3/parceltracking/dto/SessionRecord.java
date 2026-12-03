package via.sep3.parceltracking.dto;

public record SessionRecord(
    String token,
    String expiresAt,
    UserRecord user) {
}