package tr.edu.baskent.parking.server.repository;

/** Unchecked wrapper for database failures, which callers cannot sensibly recover from. */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
