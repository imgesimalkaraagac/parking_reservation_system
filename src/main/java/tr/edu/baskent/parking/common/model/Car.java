package tr.edu.baskent.parking.common.model;

/** A car needs a full-size space. */
public class Car extends Vehicle {

    private static final long serialVersionUID = 1L;

    public Car(long id, long ownerId, String plate, String brand) {
        super(id, ownerId, plate, brand);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.CAR;
    }

    @Override
    public boolean canParkIn(SpaceType spaceType) {
        return spaceType == SpaceType.CAR;
    }
}
