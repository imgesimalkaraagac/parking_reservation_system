package tr.edu.baskent.parking.common.exception;

/** Error categories that travel over the network inside a Response. */
public enum ErrorCode {
    VALIDATION, AUTHENTICATION, FORBIDDEN, NOT_FOUND, CONFLICT, SERVER_ERROR, CONNECTION
}
