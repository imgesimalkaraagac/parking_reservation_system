package tr.edu.baskent.parking.server.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;

public class VehicleRepository extends AbstractRepository<Vehicle> {

    public VehicleRepository(Database database) {
        super(database);
    }

    @Override
    protected String selectSql() {
        return "SELECT id, owner_id, plate, brand, type FROM vehicles";
    }

    @Override
    protected String idColumn() {
        return "id";
    }

    @Override
    protected Vehicle mapRow(ResultSet row) throws SQLException {
        return Vehicle.create(row.getLong("id"), row.getLong("owner_id"), row.getString("plate"),
                row.getString("brand"), VehicleType.valueOf(row.getString("type")));
    }

    public List<Vehicle> findByOwner(long ownerId) {
        return query("WHERE owner_id = ? ORDER BY plate", ownerId);
    }

    public Optional<Vehicle> findByPlate(String plate) {
        return queryOne("WHERE plate = ?", plate);
    }

    public Vehicle add(long ownerId, String plate, String brand, VehicleType type) {
        long id = insert("INSERT INTO vehicles(owner_id, plate, brand, type) VALUES (?, ?, ?, ?)",
                ownerId, plate, brand, type.name());
        return Vehicle.create(id, ownerId, plate, brand, type);
    }

    public void delete(long id) {
        update("DELETE FROM vehicles WHERE id = ?", id);
    }
}
