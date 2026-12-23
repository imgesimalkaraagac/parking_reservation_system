package tr.edu.baskent.parking.common.model;

/** A student: one active reservation, at most 8 hours. */
public class Student extends User {

    private static final long serialVersionUID = 1L;

    public Student(long id, String username, String fullName) {
        super(id, username, fullName);
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    @Override
    public int getMaxActiveReservations() {
        return 1;
    }

    @Override
    public int getMaxHours() {
        return 8;
    }
}
