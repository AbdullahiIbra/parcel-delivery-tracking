package via.sep3.parceltracking.exception;

// Keeps profile-not-found errors consistent with other project exceptions.
public class CustomerProfileNotFoundException extends RuntimeException {

  public CustomerProfileNotFoundException() {
    super("Active customer profile not found");
  }
}