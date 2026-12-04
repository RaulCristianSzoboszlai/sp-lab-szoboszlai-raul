package com.shotboard.persistence;

import com.shotboard.models.Shot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Adapter pattern - Adaptee participant: Spring Data JPA repository generated at runtime.
 */
@Repository
public interface ShotsRepository extends JpaRepository<Shot, Long> {

    @Query("SELECT s FROM Shot s WHERE s.scene.id = :sceneId ORDER BY s.number ASC")
    List<Shot> findShotsOfScene(@Param("sceneId") Long sceneId);
}
