package com.shotboard.persistence;

import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Target participant: the data access operations needed by the upper layers
 * (commands / controllers), independent of the underlying persistence technology.
 */
public interface CrudRepository<T, ID> {
    List<T> findAll();

    Optional<T> findById(ID id);

    T save(T entity);

    boolean existsById(ID id);

    void deleteById(ID id);
}
