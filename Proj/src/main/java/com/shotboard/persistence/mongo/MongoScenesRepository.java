package com.shotboard.persistence.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Adapter pattern - Adaptee participant: Spring Data MongoDB repository of the {@code scenes} collection,
 * generated at runtime (the queries are derived from the method names).
 */
@Repository
public interface MongoScenesRepository extends MongoRepository<SceneDocument, Long> {

    /**
     * The scenes of the given movies, ordered by number: {@code find({movieId: {$in: [...]}}).sort({number: 1})}.
     */
    List<SceneDocument> findByMovieIdInOrderByNumberAsc(Collection<Long> movieIds);

    List<SceneDocument> findByMovieId(Long movieId);

    void deleteByMovieId(Long movieId);
}
