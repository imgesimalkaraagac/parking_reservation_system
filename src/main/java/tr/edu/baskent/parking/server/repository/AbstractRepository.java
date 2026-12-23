package tr.edu.baskent.parking.server.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import tr.edu.baskent.parking.common.model.Entity;

/**
 * Shared JDBC code (Template Method pattern). A subclass supplies its SELECT statement, the name
 * of its id column and the conversion of one row to an object; everything else is inherited.
 */
abstract class AbstractRepository<T extends Entity> implements Repository<T> {

    private final Connection connection;

    protected AbstractRepository(Database database) {
        this.connection = database.getConnection();
    }

    /** SELECT ... FROM ... without WHERE or ORDER BY. */
    protected abstract String selectSql();

    protected abstract String idColumn();

    protected abstract T mapRow(ResultSet row) throws SQLException;

    @Override
    public Optional<T> findById(long id) {
        return queryOne("WHERE " + idColumn() + " = ?", id);
    }

    @Override
    public List<T> findAll() {
        return query("ORDER BY " + idColumn());
    }

    /** Runs the SELECT with extra clauses. Values are always bound with ?, never concatenated. */
    protected List<T> query(String clauses, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(selectSql() + " " + clauses)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(mapRow(rows));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Query failed", e);
        }
    }

    protected Optional<T> queryOne(String clauses, Object... values) {
        return query(clauses, values).stream().findFirst();
    }

    /**
     * Runs an INSERT and returns the generated id. SQLite's own function is used because some
     * versions of the JDBC driver do not support getGeneratedKeys().
     */
    protected long insert(String sql, Object... values) {
        update(sql, values);
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("SELECT last_insert_rowid()")) {
            row.next();
            return row.getLong(1);
        } catch (SQLException e) {
            throw new DataAccessException("Reading the new id failed", e);
        }
    }

    /** Runs an INSERT, UPDATE or DELETE and returns the number of affected rows. */
    protected int update(String sql, Object... values) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Update failed", e);
        }
    }

    private static void bind(PreparedStatement statement, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }
}
