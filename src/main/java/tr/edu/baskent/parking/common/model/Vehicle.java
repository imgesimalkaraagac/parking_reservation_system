package tr.edu.baskent.parking.common.model;

/** A registered vehicle. Subclasses decide which kind of space they fit into. */
public abstract class Vehicle extends Entity {

    private static final long serialVersionUID = 1L;

    private final long ownerId;
    private final String plate;
    private final String brand;

    protected Vehicle(long id, long ownerId, String plate, String brand) {
        super(id);
        this.ownerId = ownerId;
        this.plate = plate;
        this.brand = brand;
    }

    /** Factory method: builds the right subclass for a vehicle type. */
    public static Vehicle create(long id, long ownerId, String plate, String brand, VehicleType type) {
        switch (type) {
            case CAR:        return new Car(id, ownerId, plate, brand);
            case MOTORCYCLE: return new Motorcycle(id, ownerId, plate, brand);
            default: throw new IllegalArgumentException("Unknown vehicle type: " + type);
        }
    }

    public abstract VehicleType getType();

    /** Polymorphic rule: can this vehicle use the given type of space? */
    public abstract boolean canParkIn(SpaceType spaceType);

    public long getOwnerId() {
        return ownerId;
    }

    public String getPlate() {
        return plate;
    }

    public String getBrand() {
        return brand;
    }

    @Override
    public String toString() {
        return plate + " - " + brand;
    }
}
