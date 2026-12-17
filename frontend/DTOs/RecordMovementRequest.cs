namespace ParcelDeliveryTracking.Frontend.DTOs;

public class RecordMovementRequest
{
    public string MovementType { get; set; } = "Arrival";
    public int CenterId { get; set; }
}