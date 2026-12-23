package tr.edu.baskent.parking.common.exception;

/** The input is missing, malformed or outside the allowed range. */
public class ValidationException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(ErrorCode.VALIDATION, message);
    }
}
