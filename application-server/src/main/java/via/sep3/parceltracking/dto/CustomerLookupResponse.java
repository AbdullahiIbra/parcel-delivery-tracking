package via.sep3.parceltracking.dto;

public record CustomerLookupResponse(
    int id,
    String fullName,
    String email
) { }