package tr.edu.baskent.parking.common.model;

/**
 * A person with an account. The reservation limits are abstract, so each kind of user
 * supplies its own rule and the service never has to ask "is this a student?".
 *
 * The password hash is deliberately NOT a field here, because User objects are sent to clients.
 */
public abstract class User extends Entity {

    private static final long serialVersionUID = 1L;

    private final String username;
    private final String fullName;

    protected User(long id, String username, String fullName) {
        super(id);
        this.username = username;
        this.fullName = fullName;
    }

    /** Factory method: builds the right subclass for a role. */
    public static User create(long id, String username, String fullName, Role role) {
        switch (role) {
            case STUDENT: return new Student(id, username, fullName);
            case STAFF:   return new Staff(id, username, fullName);
            case ADMIN:   return new Admin(id, username, fullName);
            default: throw new IllegalArgumentException("Unknown role: " + role);
        }
    }

    public abstract Role getRole();

    /** How many reservations the user may hold at the same time. */
    public abstract int getMaxActiveReservations();

    /** The longest reservation the user may make, in hours. */
    public abstract int getMaxHours();

    /** Whether the user may manage spaces and other people's reservations. */
    public boolean canManageParking() {
        return false;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    @Override
    public String toString() {
        return fullName + " (" + getRole() + ")";
    }
}
