package tr.edu.baskent.parking.common.net;

/** A notice that the server pushes to every logged-in client without being asked. */
public record ServerEvent(Type type) implements Message {

    public enum Type {
        /** Some space was reserved, released or closed: lists on screen are out of date. */
        PARKING_CHANGED
    }
}
