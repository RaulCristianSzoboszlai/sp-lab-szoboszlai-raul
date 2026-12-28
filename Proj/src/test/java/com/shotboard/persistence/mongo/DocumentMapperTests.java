package com.shotboard.persistence.mongo;

import com.shotboard.models.CameraAngle;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.TimeOfDay;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests of the conversion model -> document -> model: no field may be lost on the way.
 */
@Tag("unit")
class DocumentMapperTests {

    private static Movie movie() {
        Movie movie = new Movie("The Last Train");
        movie.setId(1L);
        movie.setGenre("Drama");
        movie.setDirector("Ana Pop");
        movie.setDescription("A man misses the last train.");
        return movie;
    }

    private static Scene sceneOf(Movie movie) {
        Scene scene = new Scene(2, "Train station");
        scene.setId(10L);
        scene.setDescription("Empty platform");
        scene.setTimeOfDay(TimeOfDay.NIGHT);
        movie.addScene(scene);
        return scene;
    }

    private static Shot shotOf(Scene scene) {
        Shot shot = new Shot(3, "Close-up on character's face", CameraAngle.CLOSE_UP, 4, "Gara de Nord");
        shot.setId(100L);
        shot.setDialogue("I'm too late...");
        shot.setFrameImage("shot-100.png");
        scene.addShot(shot);
        return shot;
    }

    @Test
    void aMovieSurvivesTheRoundTrip() {
        Movie movie = movie();
        assertThat(movie).hasNoNullFieldsOrProperties(); // a new field must be added to this test

        assertThat(DocumentMapper.toModel(DocumentMapper.toDocument(movie)))
                .usingRecursiveComparison().isEqualTo(movie);
    }

    @Test
    void aSceneSurvivesTheRoundTripAndKeepsTheIdOfItsMovie() {
        Scene scene = sceneOf(movie());
        assertThat(scene).hasNoNullFieldsOrProperties();

        SceneDocument document = DocumentMapper.toDocument(scene);
        assertEquals(1L, document.getMovieId());
        Scene loaded = DocumentMapper.toModel(document);
        assertNull(loaded.getMovie(), "the assembler links the scene to its movie");
        assertThat(loaded).usingRecursiveComparison().ignoringFields("movie").isEqualTo(scene);
    }

    @Test
    void aShotSurvivesTheRoundTripAndKeepsTheIdOfItsScene() {
        Shot shot = shotOf(sceneOf(movie()));
        assertThat(shot).hasNoNullFieldsOrProperties();

        ShotDocument document = DocumentMapper.toDocument(shot);
        assertEquals(10L, document.getSceneId());
        Shot loaded = DocumentMapper.toModel(document);
        assertNull(loaded.getScene(), "the assembler links the shot to its scene");
        assertThat(loaded).usingRecursiveComparison().ignoringFields("scene").isEqualTo(shot);
    }

    @Test
    void aChildCannotBeStoredBeforeItsParent() {
        Scene orphanScene = new Scene(1, "Scene");
        assertEquals("A scene can be saved only after its movie",
                assertThrows(IllegalStateException.class, () -> DocumentMapper.toDocument(orphanScene)).getMessage());

        Shot shotOfUnsavedScene = new Shot(1, "Shot", null, 5, null);
        orphanScene.addShot(shotOfUnsavedScene); // the scene has no id yet
        assertEquals("A shot can be saved only after its scene",
                assertThrows(IllegalStateException.class, () -> DocumentMapper.toDocument(shotOfUnsavedScene)).getMessage());
    }
}
