package tr.edu.baskent.parking.common.exception;

/** The request clashes with the current state, e.g. the space has just been taken. */
public class ConflictException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(ErrorCode.CONFLICT, message);
    }
}
