namespace ParcelDeliveryTracking.Frontend.DTOs;

//matches java's notificationResponse, camelCase JSON maps automatically
public class NotificationDto
{
    public int Id { get; set; }
    public string TrackingNumber { get; set; } = "";
    public string OldStatus { get; set; } = "";
    public string NewStatus { get; set; } = "";
    public string OccurredAt { get; set; } = "";
}