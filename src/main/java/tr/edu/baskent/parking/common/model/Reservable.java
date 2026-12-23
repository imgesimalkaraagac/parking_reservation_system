package tr.edu.baskent.parking.common.model;

/**
 * Anything on campus that can be reserved. Parking spaces implement it today;
 * classrooms or laboratories could implement it in a later Smart Campus module.
 */
public interface Reservable {

    /** Short label shown to users, such as "A-07". */
    String getCode();

    /** False while the resource is closed, for example for maintenance. */
    boolean isInService();
}
