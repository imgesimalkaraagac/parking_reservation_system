package tr.edu.baskent.parking.server.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceType;
import tr.edu.baskent.parking.server.security.PasswordHasher;

/**
 * Opens the SQLite file, creates the tables and inserts the starting data on first use.
 * There is one shared connection; ParkingService makes sure one thread uses it at a time.
 */
public class Database implements AutoCloseable {

    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS users ("
            + "id INTEGER PRIMARY KEY, "
            + "username TEXT NOT NULL UNIQUE, "
            + "full_name TEXT NOT NULL, "
            + "role TEXT NOT NULL, "
            + "password_hash TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS vehicles ("
            + "id INTEGER PRIMARY KEY, "
            + "owner_id INTEGER NOT NULL REFERENCES users(id), "
            + "plate TEXT NOT NULL UNIQUE, "
            + "brand TEXT NOT NULL, "
            + "type TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS spaces ("
            + "id INTEGER PRIMARY KEY, "
            + "code TEXT NOT NULL UNIQUE, "
            + "zone TEXT NOT NULL, "
            + "type TEXT NOT NULL, "
            + "in_service INTEGER NOT NULL DEFAULT 1)",
        "CREATE TABLE IF NOT EXISTS reservations ("
            + "id INTEGER PRIMARY KEY, "
            + "space_id INTEGER NOT NULL REFERENCES spaces(id), "
            + "user_id INTEGER NOT NULL REFERENCES users(id), "
            + "plate TEXT NOT NULL, "
            + "start_ms INTEGER NOT NULL, "
            + "end_ms INTEGER NOT NULL, "
            + "status TEXT NOT NULL, "
            + "CHECK (end_ms > start_ms))",
        // Second line of defence behind the lock in ParkingService: the database itself
        // refuses a second ACTIVE reservation for the same space or the same vehicle.
        "CREATE UNIQUE INDEX IF NOT EXISTS one_active_per_space "
            + "ON reservations(space_id) WHERE status = 'ACTIVE'",
        "CREATE UNIQUE INDEX IF NOT EXISTS one_active_per_vehicle "
            + "ON reservations(plate) WHERE status = 'ACTIVE'"
    };

    private final Connection connection;

    /** @param file path of the database file, or ":memory:" for a temporary one */
    public Database(String file) {
        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + file);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                for (String sql : SCHEMA) {
                    statement.execute(sql);
                }
            }
            insertStartingData();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot open the database " + file, e);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    private void insertStartingData() throws SQLException {
        if (!isEmpty("spaces") || !isEmpty("users")) {
            return;
        }
        // One transaction: either all of the starting data is stored or none of it.
        connection.setAutoCommit(false);
        try {
            insertSpaces("A", SpaceType.CAR, 12);
            insertSpaces("B", SpaceType.CAR, 12);
            insertSpaces("M", SpaceType.MOTORCYCLE, 8);
            // Demo accounts. Change these passwords before any real use.
            insertUser("admin", "Parking Admin", Role.ADMIN, "admin123");
            insertUser("student", "Demo Student", Role.STUDENT, "student123");
            insertUser("staff", "Demo Staff", Role.STAFF, "staff123");
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private boolean isEmpty(String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT 1 FROM " + table + " LIMIT 1")) {
            return !rows.next();
        }
    }

    private void insertSpaces(String zone, SpaceType type, int count) throws SQLException {
        String sql = "INSERT INTO spaces(code, zone, type) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int number = 1; number <= count; number++) {
                statement.setString(1, String.format("%s-%02d", zone, number));
                statement.setString(2, zone);
                statement.setString(3, type.name());
                statement.executeUpdate();
            }
        }
    }

    private void insertUser(String username, String fullName, Role role, String password)
            throws SQLException {
        String sql = "INSERT INTO users(username, full_name, role, password_hash) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, fullName);
            statement.setString(3, role.name());
            statement.setString(4, PasswordHasher.hash(password));
            statement.executeUpdate();
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot close the database", e);
        }
    }
}
