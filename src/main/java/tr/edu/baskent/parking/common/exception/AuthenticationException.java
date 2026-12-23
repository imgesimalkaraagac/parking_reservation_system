package tr.edu.baskent.parking.common.exception;

/** The user is not logged in, or the credentials are wrong. */
public class AuthenticationException extends ParkingException {

    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(ErrorCode.AUTHENTICATION, message);
    }
}
