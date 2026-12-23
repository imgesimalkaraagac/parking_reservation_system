package tr.edu.baskent.parking.server.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.ParkingSpace;
import tr.edu.baskent.parking.common.model.ReservationStatus;
import tr.edu.baskent.parking.common.model.User;

public class ReservationRepository extends AbstractRepository<ParkingReservation> {

    public ReservationRepository(Database database) {
        super(database);
    }

    @Override
    protected String selectSql() {
        return "SELECT r.id, r.space_id, s.code, r.user_id, u.username, r.plate, "
                + "r.start_ms, r.end_ms, r.status FROM reservations r "
                + "JOIN spaces s ON s.id = r.space_id JOIN users u ON u.id = r.user_id";
    }

    @Override
    protected String idColumn() {
        return "r.id";
    }

    @Override
    protected ParkingReservation mapRow(ResultSet row) throws SQLException {
        return new ParkingReservation(row.getLong("id"), row.getLong("space_id"),
                row.getString("code"), row.getLong("user_id"), row.getString("username"),
                row.getString("plate"), Instant.ofEpochMilli(row.getLong("start_ms")),
                Instant.ofEpochMilli(row.getLong("end_ms")),
                ReservationStatus.valueOf(row.getString("status")));
    }

    public List<ParkingReservation> findActive() {
        return query("WHERE r.status = 'ACTIVE'");
    }

    public List<ParkingReservation> findByUser(long userId) {
        return query("WHERE r.user_id = ? ORDER BY r.id DESC", userId);
    }

    /** The most recent reservations of all users, newest first. */
    public List<ParkingReservation> findLatest(int limit) {
        return query("ORDER BY r.id DESC LIMIT ?", limit);
    }

    public Optional<ParkingReservation> findActiveBySpace(long spaceId) {
        return queryOne("WHERE r.space_id = ? AND r.status = 'ACTIVE'", spaceId);
    }

    public Optional<ParkingReservation> findActiveByPlate(String plate) {
        return queryOne("WHERE r.plate = ? AND r.status = 'ACTIVE'", plate);
    }

    public int countActiveByUser(long userId) {
        return query("WHERE r.user_id = ? AND r.status = 'ACTIVE'", userId).size();
    }

    public ParkingReservation add(ParkingSpace space, User user, String plate, Instant start, Instant end) {
        long id = insert("INSERT INTO reservations(space_id, user_id, plate, start_ms, end_ms, status) "
                        + "VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                space.getId(), user.getId(), plate, start.toEpochMilli(), end.toEpochMilli());
        return new ParkingReservation(id, space.getId(), space.getCode(), user.getId(),
                user.getUsername(), plate, start, end, ReservationStatus.ACTIVE);
    }

    public void setStatus(long id, ReservationStatus status) {
        update("UPDATE reservations SET status = ? WHERE id = ?", status.name(), id);
    }

    /** Marks every reservation whose time is over as COMPLETED and returns how many there were. */
    public int completeExpired(Instant now) {
        return update("UPDATE reservations SET status = 'COMPLETED' "
                + "WHERE status = 'ACTIVE' AND end_ms <= ?", now.toEpochMilli());
    }
}
