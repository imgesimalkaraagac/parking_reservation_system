package tr.edu.baskent.parking.common.model;

/** Parking administrator: staff limits plus management rights. */
public class Admin extends User {

    private static final long serialVersionUID = 1L;

    public Admin(long id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    @Override
    public int getMaxActiveReservations() {
        return 2;
    }

    @Override
    public int getMaxHours() {
        return 12;
    }

    @Override
    public boolean canManageParking() {
        return true;
    }
}
