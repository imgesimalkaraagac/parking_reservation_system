package tr.edu.baskent.parking.common.model;

/** Academic or administrative staff: two active reservations, at most 12 hours. */
public class Staff extends User {

    private static final long serialVersionUID = 1L;

    public Staff(long id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.STAFF;
    }

    @Override
    public int getMaxActiveReservations() {
        return 2;
    }

    @Override
    public int getMaxHours() {
        return 12;
    }
}
