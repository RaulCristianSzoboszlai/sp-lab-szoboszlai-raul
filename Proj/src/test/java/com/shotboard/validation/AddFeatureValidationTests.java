package com.shotboard.validation;

import com.shotboard.ShotBoardIntegrationTest;
import com.shotboard.TestImages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validation of the {@code <add>} functionality: REQ-01 ... REQ-06 of {@code docs/VALIDATION_PLAN.md}.
 */
@ShotBoardIntegrationTest
@Tag("validation")
@DisplayName("Validation: add, edit and delete")
class AddFeatureValidationTests extends ValidationTestSupport {

    @Test
    @DisplayName("REQ-01: a user can create a movie with title, genre, director and description")
    void createAMovie() throws Exception {
        // When the user creates a movie
        JsonNode created = create("/api/movies", fields("title", "The Last Train", "genre", "Drama",
                "director", "Ana Popescu", "description", "A man runs to catch the last night train."));

        // Then the movie is saved with everything the user entered, and has no scenes yet
        JsonNode movie = view("/api/movies/" + id(created));
        assertEquals("The Last Train", movie.get("title").asString());
        assertEquals("Drama", movie.get("genre").asString());
        assertEquals("Ana Popescu", movie.get("director").asString());
        assertEquals("A man runs to catch the last night train.", movie.get("description").asString());
        assertEquals(0, movie.get("sceneCount").asInt());
    }

    @Test
    @DisplayName("REQ-02: a user can add scenes to a movie; they are numbered in order")
    void addScenesToAMovie() throws Exception {
        // Given a movie
        long movieId = createMovie("Scenes");
        String scenes = "/api/movies/" + movieId + "/scenes";

        // When the user adds two scenes without choosing a number
        create(scenes, fields("title", "Train station", "timeOfDay", "NIGHT", "description", "An empty platform."));
        create(scenes, fields("title", "Inside the train", "timeOfDay", "DAY"));

        // Then the movie has the scenes 1 and 2, with their details
        JsonNode saved = view(scenes);
        assertEquals(List.of("1", "2"), values(saved, "number"));
        assertEquals(List.of("Train station", "Inside the train"), values(saved, "title"));
        assertEquals(List.of("NIGHT", "DAY"), values(saved, "timeOfDay"));
        assertEquals("An empty platform.", saved.get(0).get("description").asString());
        assertEquals(2, view("/api/movies/" + movieId).get("sceneCount").asInt());
    }

    @Test
    @DisplayName("REQ-03: a user can add shots to a scene, with dialogue, camera angle, duration and location")
    void addShotsToAScene() throws Exception {
        // Given a movie with a scene
        long sceneId = createScene(createMovie("Shots"), "Train station");
        String shots = "/api/scenes/" + sceneId + "/shots";

        // When the user adds a shot with all its details and one with only what is required
        create(shots, fields("description", "Close-up on character's face", "cameraAngle", "CLOSE_UP",
                "durationSeconds", 4, "location", "Gara de Nord", "dialogue", "I'm too late..."));
        create(shots, fields("description", "Train leaving", "durationSeconds", 6));

        // Then the shots are 1.1 and 1.2, and nothing the user entered is lost
        JsonNode saved = view(shots);
        assertEquals(List.of("1.1", "1.2"), values(saved, "code"));
        JsonNode shot = saved.get(0);
        assertEquals("Close-up on character's face", shot.get("description").asString());
        assertEquals("CLOSE_UP", shot.get("cameraAngle").asString());
        assertEquals(4, shot.get("durationSeconds").asInt());
        assertEquals("Gara de Nord", shot.get("location").asString());
        assertEquals("I'm too late...", shot.get("dialogue").asString());
    }

    @Test
    @DisplayName("REQ-04: the storyboard image of a shot is optional and can be uploaded, replaced and removed")
    void uploadAStoryboardImage() throws Exception {
        // Given a shot without an image
        long shotId = createShot(createScene(createMovie("Frames"), "Scene"), "Wide shot", 8);
        assertFalse(view("/api/shots/" + shotId).get("hasFrame").asBoolean());

        // When the user uploads an image, then replaces it
        json(200, uploadFrame(shotId, "sketch.png", "image/png", TestImages.png()));
        assertEquals("image/png", frameType(shotId));
        json(200, uploadFrame(shotId, "photo.jpg", "image/jpeg", TestImages.jpg()));

        // Then the shot has the new image
        assertTrue(view("/api/shots/" + shotId).get("hasFrame").asBoolean());
        assertEquals("image/jpeg", frameType(shotId));

        // And the image can be removed without losing the shot
        delete(framePath(shotId));
        assertFalse(view("/api/shots/" + shotId).get("hasFrame").asBoolean());
        assertDoesNotExist(framePath(shotId));
    }

    private String frameType(long shotId) throws Exception {
        return api.getBytes(framePath(shotId)).headers().firstValue("Content-Type").orElseThrow();
    }

    @Test
    @DisplayName("REQ-05: a user can edit a movie, a scene and a shot")
    void editEveryElement() throws Exception {
        // Given a movie with a scene and a shot
        long movieId = createMovie("Draft");
        long sceneId = createScene(movieId, "Draft scene");
        long shotId = createShot(sceneId, "Draft shot", 5);

        // When the user edits all of them
        update("/api/movies/" + movieId, fields("title", "Final", "genre", "Comedy"));
        update("/api/scenes/" + sceneId, fields("title", "Final scene", "number", 4, "timeOfDay", "DAY"));
        update("/api/shots/" + shotId, fields("description", "Final shot", "number", 2, "durationSeconds", 9));

        // Then the new values are saved, and the code of the shot follows the new numbers
        JsonNode movie = view("/api/movies/" + movieId);
        assertEquals("Final", movie.get("title").asString());
        assertEquals("Comedy", movie.get("genre").asString());
        assertEquals("Final scene", view("/api/scenes/" + sceneId).get("title").asString());
        JsonNode shot = view("/api/shots/" + shotId);
        assertEquals("Final shot", shot.get("description").asString());
        assertEquals("4.2", shot.get("code").asString());
        assertEquals(9, shot.get("durationSeconds").asInt());
    }

    @Test
    @DisplayName("REQ-06: a user can delete a shot, a scene and a movie, together with everything below them")
    void deleteEveryElement() throws Exception {
        // Given a movie with two scenes and three shots, one of them with an image
        long movieId = createMovie("To delete");
        long firstScene = createScene(movieId, "First");
        long secondScene = createScene(movieId, "Second");
        long shot = createShot(firstScene, "Deleted alone", 1);
        long shotOfFirstScene = createShot(firstScene, "Deleted with its scene", 2);
        long shotOfSecondScene = createShot(secondScene, "Deleted with the movie", 3);
        json(200, uploadFrame(shotOfFirstScene, "f.png", "image/png", TestImages.png()));

        // When a shot is deleted, then only that shot disappears
        delete("/api/shots/" + shot);
        assertDoesNotExist("/api/shots/" + shot);
        assertEquals(List.of("Deleted with its scene"),
                values(view("/api/scenes/" + firstScene + "/shots"), "description"));

        // When a scene is deleted, then its shots and images disappear, the other scene stays
        delete("/api/scenes/" + firstScene);
        assertDoesNotExist("/api/scenes/" + firstScene);
        assertDoesNotExist("/api/shots/" + shotOfFirstScene);
        assertDoesNotExist(framePath(shotOfFirstScene));
        assertEquals(List.of("Second"), values(view("/api/movies/" + movieId + "/scenes"), "title"));

        // When the movie is deleted, then nothing of it is left
        delete("/api/movies/" + movieId);
        assertDoesNotExist("/api/movies/" + movieId);
        assertDoesNotExist("/api/scenes/" + secondScene);
        assertDoesNotExist("/api/shots/" + shotOfSecondScene);
    }
}
