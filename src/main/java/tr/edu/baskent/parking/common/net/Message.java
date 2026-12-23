package tr.edu.baskent.parking.common.net;

import java.io.Serializable;

/** Anything that travels over the socket: a Request, its Response, or an unrequested ServerEvent. */
public sealed interface Message extends Serializable permits Request, Response, ServerEvent {
}
