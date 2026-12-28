package com.shotboard.persistence;

import com.shotboard.ShotBoardIntegrationTest;
import com.shotboard.models.CameraAngle;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.mongo.MovieDocument;
import com.shotboard.persistence.mongo.SceneDocument;
import com.shotboard.persistence.mongo.ShotDocument;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The adapters on a real MongoDB: what ends up in the collections and how the tree is rebuilt.
 * The REST behaviour itself is covered by the non-regression tests; these check what JPA used to do for us
 * (ids, links, cascade, unique constraints). Every test works on its own movie, so the data of the other
 * test classes sharing the database does not matter.
 */
@ShotBoardIntegrationTest
class MongoAdaptersIntegrationTests {

    @Autowired
    private CrudRepository<Movie, Long> movies;

    @Autowired
    private ChildCrudRepository<Scene, Long> scenes;

    @Autowired
    private ChildCrudRepository<Shot, Long> shots;

    @Autowired
    private MongoTemplate mongo;

    /**
     * A movie with two scenes (numbers 2 and 1, saved in this order) and three shots, saved with one call.
     */
    private Movie saveMovieTree() {
        Movie movie = new Movie("Adapter test");
        Scene second = new Scene(2, "Second");
        Scene first = new Scene(1, "First");
        movie.addScene(second);
        movie.addScene(first);
        first.addShot(new Shot(2, "First scene, shot 2", CameraAngle.WIDE, 4, "Set A"));
        first.addShot(new Shot(1, "First scene, shot 1", CameraAngle.CLOSE_UP, 3, "Set A"));
        second.addShot(new Shot(1, "Second scene, shot 1", CameraAngle.MEDIUM, 5, null));
        return movies.save(movie);
    }

    private long count(String collection, String field, Object value) {
        return mongo.count(Query.query(Criteria.where(field).is(value)), collection);
    }

    @Test
    void savingANewMovieSavesItsScenesAndShotsWithNumericIds() {
        Movie movie = saveMovieTree();

        assertEquals(1, count(MovieDocument.COLLECTION, "_id", movie.getId()));
        assertEquals(2, count(SceneDocument.COLLECTION, "movieId", movie.getId()));
        Scene first = movie.getScenes().get(1);
        assertEquals(2, count(ShotDocument.COLLECTION, "sceneId", first.getId()));

        Document stored = mongo.getCollection(ShotDocument.COLLECTION)
                .find(new Document("_id", first.getShots().getFirst().getId())).first();
        assertInstanceOf(Long.class, stored.get("_id"));
        assertEquals(first.getId(), stored.get("sceneId"));
        assertEquals("WIDE", stored.get("cameraAngle"));
        assertFalse(stored.containsKey("frameImage"), "null fields are not written");
    }

    @Test
    void theIdsComeFromTheCountersCollection() {
        Movie a = movies.save(new Movie("Counter A"));
        Movie b = movies.save(new Movie("Counter B"));

        assertEquals(a.getId() + 1, b.getId());
        Document counter = mongo.getCollection("counters").find(new Document("_id", "movies")).first();
        assertTrue(((Number) counter.get("seq")).longValue() >= b.getId());
    }

    @Test
    void aLoadedMovieIsAFullTreeOrderedByNumber() {
        Movie saved = saveMovieTree();

        Movie movie = movies.findById(saved.getId()).orElseThrow();

        assertEquals(List.of(1, 2), movie.getScenes().stream().map(Scene::getNumber).toList());
        Scene first = movie.getScenes().getFirst();
        assertSame(movie, first.getMovie());
        assertEquals(List.of("1.1", "1.2"), first.getShots().stream().map(Shot::getCode).toList());
        assertEquals(3, movie.getScenes().stream().mapToInt(Scene::getShotCount).sum());
    }

    @Test
    void aLoadedShotKnowsItsSceneAndMovie() {
        Movie saved = saveMovieTree();
        Shot savedShot = saved.getScenes().get(1).getShots().getFirst();

        Shot shot = shots.findById(savedShot.getId()).orElseThrow();

        assertEquals("1.2", shot.getCode());
        assertEquals(saved.getId(), shot.getScene().getMovie().getId());
        assertEquals(List.of(1, 2), shots.findAllByParentId(shot.getSceneId()).stream().map(Shot::getNumber).toList());
        assertEquals(List.of(1, 2), scenes.findAllByParentId(saved.getId()).stream().map(Scene::getNumber).toList());
    }

    @Test
    void deletingAMovieDeletesItsScenesAndShots() {
        Movie movie = saveMovieTree();
        List<Long> sceneIds = movie.getScenes().stream().map(Scene::getId).toList();

        movies.deleteById(movie.getId());

        assertFalse(movies.existsById(movie.getId()));
        assertEquals(0, count(SceneDocument.COLLECTION, "movieId", movie.getId()));
        assertEquals(0, mongo.count(Query.query(Criteria.where("sceneId").in(sceneIds)), ShotDocument.COLLECTION));
    }

    @Test
    void deletingASceneDeletesItsShotsOnly() {
        Movie movie = saveMovieTree();
        Scene first = movie.getScenes().get(1);
        Scene second = movie.getScenes().getFirst();

        scenes.deleteById(first.getId());

        assertFalse(scenes.existsById(first.getId()));
        assertEquals(0, count(ShotDocument.COLLECTION, "sceneId", first.getId()));
        assertEquals(1, count(ShotDocument.COLLECTION, "sceneId", second.getId()));
        assertEquals(1, movies.findById(movie.getId()).orElseThrow().getSceneCount());
    }

    @Test
    void theUniqueIndexRejectsTwoScenesWithTheSameNumber() {
        Movie movie = movies.save(new Movie("Unique numbers"));
        Scene scene = new Scene(1, "One");
        movie.addScene(scene);
        scenes.save(scene);

        Scene duplicate = new Scene(1, "Also one");
        movie.addScene(duplicate);

        // the commands check the number first; the index catches two requests racing past that check
        assertThrows(DuplicateKeyException.class, () -> scenes.save(duplicate));
        assertEquals(1, count(SceneDocument.COLLECTION, "movieId", movie.getId()));
    }
}
