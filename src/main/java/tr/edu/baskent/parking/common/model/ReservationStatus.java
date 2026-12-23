package tr.edu.baskent.parking.common.model;

/** Life cycle of a reservation: ACTIVE, then either CANCELLED or COMPLETED. */
public enum ReservationStatus {
    ACTIVE, CANCELLED, COMPLETED
}
