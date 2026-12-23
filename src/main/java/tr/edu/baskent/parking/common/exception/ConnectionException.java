package tr.edu.baskent.parking.common.exception;

/** The client cannot reach the server. */
public class ConnectionException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public ConnectionException(String message) {
        super(ErrorCode.CONNECTION, message);
    }
}
