namespace ParcelDeliveryTracking.Frontend.DTOs;

//one entry in a shipment's history ("In Transit" at 13:30)
public class StatusHistoryEntryDto
{
    public string Status { get; set; } = "";
    public string EventType { get; set; } = "";
    public DateTime Timestamp { get; set; } //sent as UTC, convert with ToLocalTime() for display
}