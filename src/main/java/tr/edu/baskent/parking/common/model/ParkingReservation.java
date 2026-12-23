package tr.edu.baskent.parking.common.model;

import java.time.Instant;

/** A reservation of one space, by one user, for one vehicle, over a time interval. */
public class ParkingReservation extends Entity {

    private static final long serialVersionUID = 1L;

    private final long spaceId;
    private final String spaceCode;
    private final long userId;
    private final String username;
    private final String plate;
    private final Instant start;
    private final Instant end;
    private final ReservationStatus status;

    public ParkingReservation(long id, long spaceId, String spaceCode, long userId, String username,
                              String plate, Instant start, Instant end, ReservationStatus status) {
        super(id);
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("A reservation must end after it starts.");
        }
        this.spaceId = spaceId;
        this.spaceCode = spaceCode;
        this.userId = userId;
        this.username = username;
        this.plate = plate;
        this.start = start;
        this.end = end;
        this.status = status;
    }

    public boolean isActive() {
        return status == ReservationStatus.ACTIVE;
    }

    public boolean belongsTo(User user) {
        return userId == user.getId();
    }

    public long getSpaceId() {
        return spaceId;
    }

    public String getSpaceCode() {
        return spaceCode;
    }

    public long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getPlate() {
        return plate;
    }

    public Instant getStart() {
        return start;
    }

    public Instant getEnd() {
        return end;
    }

    public ReservationStatus getStatus() {
        return status;
    }
}
