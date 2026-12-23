package tr.edu.baskent.parking.common.exception;

/** The requested record does not exist. */
public class NotFoundException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(ErrorCode.NOT_FOUND, message);
    }
}
