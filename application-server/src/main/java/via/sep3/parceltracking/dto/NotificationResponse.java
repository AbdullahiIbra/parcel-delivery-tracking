package via.sep3.parceltracking.dto;

//one inbox row as blazor receives it, no customer ID, the caller is always the owner
public record NotificationResponse(
    int id,
    String trackingNumber,
    String oldStatus,
    String newStatus,
    String occurredAt
)
{
}
