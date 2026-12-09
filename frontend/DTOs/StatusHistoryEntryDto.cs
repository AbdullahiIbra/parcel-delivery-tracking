namespace ParcelDeliveryTracking.Frontend.DTOs;

public class StatusHistoryEntryDto
{
    public string Status { get; set; } = "";
    public string Timestamp { get; set; } = "";
    public string EventType { get; set; } = "";
    public int? CenterId { get; set; }
}