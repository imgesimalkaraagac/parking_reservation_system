package tr.edu.baskent.parking.common.model;

import java.io.Serializable;
import java.time.Instant;

/**
 * What one client is allowed to see about a space. It says THAT a space is taken and until when,
 * but not by whom, so other people's plates and names never leave the server.
 *
 * @param reservationId id of the caller's own reservation, or 0 when the space is not theirs
 */
public record SpaceStatus(ParkingSpace space, boolean occupied, long reservationId, Instant occupiedUntil)
        implements Serializable {

    public boolean isMine() {
        return reservationId != 0;
    }

    public boolean isAvailable() {
        return space.isInService() && !occupied;
    }
}
