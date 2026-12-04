package com.shotboard.persistence;

import com.shotboard.models.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Adapter pattern - Adaptee participant: Spring Data JPA repository generated at runtime.
 */
@Repository
public interface MoviesRepository extends JpaRepository<Movie, Long> {
}
