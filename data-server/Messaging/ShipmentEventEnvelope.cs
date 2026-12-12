namespace ParcelDeliveryTracking.DataServer.Messaging;

//outer level of event JSON (T04)
public record ShipmentEventEnvelope(
    Guid EventId,           //unique per event
    string? EventType,      //like "shipmentStatusCHanged"
    int EventVersion,       //1
    DateTimeOffset OccurredAt,//when the status changed
    ShipmentStatusChangedPayload? Payload);