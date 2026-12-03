package via.sep3.parceltracking.dto;

public record LoginResponse(
    String token,
    String expiresAt,
    AccountResponse account) {
}