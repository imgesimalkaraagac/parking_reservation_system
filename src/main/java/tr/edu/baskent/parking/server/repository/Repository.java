package tr.edu.baskent.parking.server.repository;

import java.util.List;
import java.util.Optional;

import tr.edu.baskent.parking.common.model.Entity;

/** Read operations that every repository offers, whatever the storage technology behind it. */
public interface Repository<T extends Entity> {

    Optional<T> findById(long id);

    List<T> findAll();
}
