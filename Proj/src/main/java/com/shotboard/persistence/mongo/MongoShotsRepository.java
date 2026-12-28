package com.shotboard.persistence.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Adapter pattern - Adaptee participant: Spring Data MongoDB repository of the {@code shots} collection,
 * generated at runtime (the queries are derived from the method names).
 */
@Repository
public interface MongoShotsRepository extends MongoRepository<ShotDocument, Long> {

    /**
     * The shots of the given scenes, ordered by number: {@code find({sceneId: {$in: [...]}}).sort({number: 1})}.
     */
    List<ShotDocument> findBySceneIdInOrderByNumberAsc(Collection<Long> sceneIds);

    void deleteBySceneId(Long sceneId);

    void deleteBySceneIdIn(Collection<Long> sceneIds);
}
