namespace ParcelDeliveryTracking.DataServer.Messaging;

//the "payload" obj inside the envelope
public record ShipmentStatusChangedPayload(
    int TrackingEventId,    //the statusHistory row
    int ShipmentId,
    string? TrackingNumber,
    int CustomerId,         //who gets notification
    string? OldStatus,
    string? NewStatus);