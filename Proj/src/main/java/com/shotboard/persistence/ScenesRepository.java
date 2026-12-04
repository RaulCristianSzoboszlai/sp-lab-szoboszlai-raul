package com.shotboard.persistence;

import com.shotboard.models.Scene;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Adapter pattern - Adaptee participant: Spring Data JPA repository generated at runtime.
 */
@Repository
public interface ScenesRepository extends JpaRepository<Scene, Long> {

    @Query("SELECT s FROM Scene s WHERE s.movie.id = :movieId ORDER BY s.number ASC")
    List<Scene> findScenesOfMovie(@Param("movieId") Long movieId);
}
