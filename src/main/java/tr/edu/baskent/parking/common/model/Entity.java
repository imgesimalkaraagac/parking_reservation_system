package tr.edu.baskent.parking.common.model;

import java.io.Serializable;

/** Base class of every object that is stored in the database and has a numeric identity. */
public abstract class Entity implements Serializable {

    private static final long serialVersionUID = 1L;

    private final long id;

    protected Entity(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }

    /** Two entities are equal when they are of the same class and have the same id. */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other != null && getClass() == other.getClass() && id == ((Entity) other).id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }
}
