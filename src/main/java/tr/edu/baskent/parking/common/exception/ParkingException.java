package tr.edu.baskent.parking.common.exception;

/** Root of the application's checked exceptions. The message is safe to show to the user. */
public class ParkingException extends Exception {

    private static final long serialVersionUID = 1L;

    private final ErrorCode code;

    public ParkingException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
