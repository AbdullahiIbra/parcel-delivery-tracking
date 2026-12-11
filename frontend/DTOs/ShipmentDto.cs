namespace ParcelDeliveryTracking.Frontend.DTOs;

// matches the JSON returned by GET/api/shipments/{trackingNr}, /api/shipments/my, and movement endpoints.
// nullable fields are null when they were not filled at registration or not at a center.
public class ShipmentDto
{
    public string TrackingNumber { get; set; } = "";
    public string Sender { get; set; } = "";
    public string Recipient { get; set; } = "";
    public string Status { get; set; } = "";
    public DateTime CreatedAt { get; set; }

    public int? CustomerId { get; set; }
    public int? CurrentCenterId { get; set; }
    public ContactDetailsDto? SenderContact { get; set; }
    public ContactDetailsDto? RecipientContact { get; set; }

    public string? ParcelDescription { get; set; }
    public double? Weight { get; set; }
    public double? LengthCm { get; set; }
    public double? WidthCm { get; set; }
    public double? HeightCm { get; set; }

    // already sorted oldest -> newest by backend
    public List<StatusHistoryEntryDto> History { get; set; } = new();
}