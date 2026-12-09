namespace ParcelDeliveryTracking.Frontend.DTOs;

public class ShipmentDto
{
    public string TrackingNumber { get; set; } = "";
    public string Sender { get; set; } = "";
    public string Recipient { get; set; } = "";
    public string Status { get; set; } = "";
    public DateTime CreatedAt { get; set; }
    public int? CurrentCenterId { get; set; }
    public string? ParcelDescription { get; set; }
    public double? Weight { get; set; }
    public List<StatusHistoryEntryDto> History { get; set; } = new();
}