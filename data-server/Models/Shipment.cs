namespace ParcelDeliveryTracking.DataServer.Models;

public class Shipment
{
    public int Id { get; set; }
    public string TrackingNumber { get; set; } = "";
    public string Sender { get; set; } = "";
    public string Recipient { get; set; } = "";
    public string Status { get; set; } = "Registered";
    public DateTime CreatedAt { get; set; } = DateTime.UtcNow;
    public List<StatusHistory> History { get; set; } = new List<StatusHistory>();
}
