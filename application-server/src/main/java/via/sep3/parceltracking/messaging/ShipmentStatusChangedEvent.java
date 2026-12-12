package via.sep3.parceltracking.messaging;

import java.time.Instant;
import java.util.UUID;

// JSON envelope shared with the C# notification consumer.
public record ShipmentStatusChangedEvent(
    UUID eventId,
    String eventType,
    int eventVersion,
    Instant occurredAt,
    Payload payload
) {
  // Use IDs and timestamps returned by the saved tracking event.
  public static ShipmentStatusChangedEvent create(
      Instant occurredAt,
      int trackingEventId,
      int shipmentId,
      String trackingNumber,
      int customerId,
      String oldStatus,
      String newStatus
  ) {
    return new ShipmentStatusChangedEvent(
        UUID.randomUUID(),
        "ShipmentStatusChanged",
        1,
        occurredAt,
        new Payload(
            trackingEventId,
            shipmentId,
            trackingNumber,
            customerId,
            oldStatus,
            newStatus
        )
    );
  }

  // No names, addresses or contact details belong in this event.
  public record Payload(
      int trackingEventId,
      int shipmentId,
      String trackingNumber,
      int customerId,
      String oldStatus,
      String newStatus
  ) {
  }
}