package tr.edu.baskent.parking.common.net;

import java.util.Map;

/**
 * A client's request.
 *
 * @param id     chosen by the client; the response carries the same id
 * @param params plain text parameters, which the server parses and validates
 */
public record Request(long id, RequestType type, Map<String, String> params) implements Message {
}
