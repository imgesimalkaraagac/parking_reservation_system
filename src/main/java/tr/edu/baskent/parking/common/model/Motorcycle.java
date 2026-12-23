package tr.edu.baskent.parking.common.model;

/** A motorcycle only uses motorcycle bays, so that full-size spaces stay free for cars. */
public class Motorcycle extends Vehicle {

    private static final long serialVersionUID = 1L;

    public Motorcycle(long id, long ownerId, String plate, String brand) {
        super(id, ownerId, plate, brand);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.MOTORCYCLE;
    }

    @Override
    public boolean canParkIn(SpaceType spaceType) {
        return spaceType == SpaceType.MOTORCYCLE;
    }
}
