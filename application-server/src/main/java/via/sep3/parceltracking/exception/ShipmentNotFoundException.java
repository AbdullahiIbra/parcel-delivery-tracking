package via.sep3.parceltracking.exception;

public class ShipmentNotFoundException extends RuntimeException {

    public ShipmentNotFoundException(String trackingNumber) {
        super("Shipment " + trackingNumber + " not found");
    }
}
