package via.sep3.parceltracking.exception;

public class InvalidTransitionException extends RuntimeException {

    public InvalidTransitionException(String from, String to) {
        super("Invalid status transition: " + from + " -> " + to);
    }
}
