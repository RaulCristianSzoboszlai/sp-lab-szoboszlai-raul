package com.shotboard.persistence.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Adapter pattern - Adaptee participant: Spring Data MongoDB repository of the {@code movies} collection,
 * generated at runtime.
 */
@Repository
public interface MongoMoviesRepository extends MongoRepository<MovieDocument, Long> {
}
