package tr.edu.baskent.parking.server.repository;

import java.sql.ResultSet;
import java.sql.SQLException;

import tr.edu.baskent.parking.common.model.ParkingSpace;
import tr.edu.baskent.parking.common.model.SpaceType;

public class SpaceRepository extends AbstractRepository<ParkingSpace> {

    public SpaceRepository(Database database) {
        super(database);
    }

    @Override
    protected String selectSql() {
        return "SELECT id, code, zone, type, in_service FROM spaces";
    }

    @Override
    protected String idColumn() {
        return "id";
    }

    @Override
    protected ParkingSpace mapRow(ResultSet row) throws SQLException {
        return new ParkingSpace(row.getLong("id"), row.getString("code"), row.getString("zone"),
                SpaceType.valueOf(row.getString("type")), row.getInt("in_service") == 1);
    }

    public void setInService(long id, boolean inService) {
        update("UPDATE spaces SET in_service = ? WHERE id = ?", inService ? 1 : 0, id);
    }
}
