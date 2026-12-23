package tr.edu.baskent.parking.common.net;

import java.io.Serializable;

import tr.edu.baskent.parking.common.exception.ErrorCode;

/** The answer to one request: either data, or an error code with a message. */
public record Response(long requestId, Serializable data, ErrorCode error, String message)
        implements Message {

    public static Response ok(long requestId, Serializable data) {
        return new Response(requestId, data, null, null);
    }

    public static Response failure(long requestId, ErrorCode error, String message) {
        return new Response(requestId, null, error, message);
    }

    public boolean isOk() {
        return error == null;
    }
}
