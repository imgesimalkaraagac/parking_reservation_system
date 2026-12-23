package tr.edu.baskent.parking.common.exception;

/** The user is logged in but is not allowed to do this. */
public class AccessDeniedException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(ErrorCode.FORBIDDEN, message);
    }
}
