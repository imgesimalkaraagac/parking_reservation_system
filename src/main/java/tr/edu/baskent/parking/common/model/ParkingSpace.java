package tr.edu.baskent.parking.common.model;

/** One physical parking space. */
public class ParkingSpace extends Entity implements Reservable {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final String zone;
    private final SpaceType type;
    private final boolean inService;

    public ParkingSpace(long id, String code, String zone, SpaceType type, boolean inService) {
        super(id);
        this.code = code;
        this.zone = zone;
        this.type = type;
        this.inService = inService;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public boolean isInService() {
        return inService;
    }

    public String getZone() {
        return zone;
    }

    public SpaceType getType() {
        return type;
    }

    @Override
    public String toString() {
        return code;
    }
}
