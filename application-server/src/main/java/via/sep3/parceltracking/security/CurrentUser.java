package via.sep3.parceltracking.security;

public record CurrentUser(
    int id,
    String fullName,
    String email,
    Role role) {
}