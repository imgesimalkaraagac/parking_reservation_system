package tr.edu.baskent.parking.server.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.User;

public class UserRepository extends AbstractRepository<User> {

    /** A user together with the password hash. Never leaves the server. */
    public record Credentials(User user, String passwordHash) {
    }

    private final Database database;

    public UserRepository(Database database) {
        super(database);
        this.database = database;
    }

    @Override
    protected String selectSql() {
        return "SELECT id, username, full_name, role FROM users";
    }

    @Override
    protected String idColumn() {
        return "id";
    }

    @Override
    protected User mapRow(ResultSet row) throws SQLException {
        return User.create(row.getLong("id"), row.getString("username"),
                row.getString("full_name"), Role.valueOf(row.getString("role")));
    }

    public Optional<User> findByUsername(String username) {
        return queryOne("WHERE username = ?", username);
    }

    public Optional<Credentials> findCredentials(String username) {
        Optional<User> user = findByUsername(username);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        String sql = "SELECT password_hash FROM users WHERE id = ?";
        try (var statement = database.getConnection().prepareStatement(sql)) {
            statement.setLong(1, user.get().getId());
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return Optional.of(new Credentials(user.get(), row.getString(1)));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Query failed", e);
        }
    }

    public User add(String username, String fullName, Role role, String passwordHash) {
        long id = insert("INSERT INTO users(username, full_name, role, password_hash) VALUES (?, ?, ?, ?)",
                username, fullName, role.name(), passwordHash);
        return User.create(id, username, fullName, role);
    }
}
