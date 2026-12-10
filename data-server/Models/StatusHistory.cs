namespace ParcelDeliveryTracking.DataServer.Models;

public class StatusHistory
{
    public int Id { get; set; }
    public int ShipmentId { get; set; }
    public string EventType { get; set; } = "Status Update";
    public int? CenterId { get; set; }
    public string Status { get; set; } = "";
    public DateTime Timestamp { get; set; } = DateTime.UtcNow;
}
