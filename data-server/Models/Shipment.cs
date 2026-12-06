using Microsoft.EntityFrameworkCore;

namespace ParcelDeliveryTracking.DataServer.Models;

public class Shipment
{
    public int Id { get; set; }
    public string TrackingNumber { get; set; } = "";
    public string Sender { get; set; } = "";
    public string Recipient { get; set; } = "";
    public string? SenderStreetAddress { get; set; }
    public string? SenderPostalCode { get; set; }
    public string? SenderCity { get; set; }
    public string? SenderCountry { get; set; }
    public string? SenderEmail { get; set; }
    public string? SenderPhoneNumber { get; set; }
    public string? RecipientStreetAddress { get; set; }
    public string? RecipientPostalCode { get; set; }
    public string? RecipientCity { get; set; }
    public string? RecipientCountry { get; set; }
    public string? RecipientEmail { get; set; }
    public string? RecipientPhoneNumber { get; set; }
    public int? CurrentCenterId { get; set; }
    public int? CustomerId { get; set; }
    public string? ParcelDescription { get; set; }
    [Precision(10, 2)]
    public decimal? Weight { get; set; }
    [Precision(10, 2)]
    public decimal? LengthCm { get; set; }
    [Precision(10, 2)]
    public decimal? WidthCm { get; set; }
    [Precision(10, 2)]
    public decimal? HeightCm { get; set; }
    public string Status { get; set; } = "Registered";
    public DateTime CreatedAt { get; set; } = DateTime.UtcNow;
    public List<StatusHistory> History { get; set; } = new List<StatusHistory>();
}
