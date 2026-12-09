package via.sep3.parceltracking.messaging;

public interface IMessagePublisher {

  // True means the broker confirmed a routed publication.
  // False means publication failed; the saved status remains unchanged.
  boolean publishStatusChanged(ShipmentStatusChangedEvent event);
}