package com.shotboard.validation;

import com.shotboard.ShotBoardIntegrationTest;
import com.shotboard.TestImages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validation of the {@code <view>} functionality: REQ-07 ... REQ-09 of {@code docs/VALIDATION_PLAN.md}.
 */
@ShotBoardIntegrationTest
@Tag("validation")
@DisplayName("Validation: view")
class ViewFeatureValidationTests extends ValidationTestSupport {

    @Test
    @DisplayName("REQ-07: a user can list all the movies, with their number of scenes")
    void listAllMovies() throws Exception {
        // Given two movies, one of them with a scene
        long first = createMovie("Listed 1");
        long second = createMovie("Listed 2");
        createScene(second, "Scene");

        // When the user lists the movies
        JsonNode movies = view("/api/movies");

        // Then both are in the list
        assertEquals("Listed 1", movieIn(movies, first).get("title").asString());
        assertEquals(0, movieIn(movies, first).get("sceneCount").asInt());
        assertEquals("Listed 2", movieIn(movies, second).get("title").asString());
        assertEquals(1, movieIn(movies, second).get("sceneCount").asInt());
    }

    private static JsonNode movieIn(JsonNode movies, long id) {
        for (JsonNode movie : movies) {
            if (id(movie) == id) {
                return movie;
            }
        }
        throw new AssertionError("Movie " + id + " is not in the list " + movies);
    }

    @Test
    @DisplayName("REQ-08: a user can view a movie as a tree Movie -> Scenes -> Shots, ordered by number")
    void viewAMovieAsATree() throws Exception {
        // Given a movie whose second scene was added first
        long movieId = createMovie("The Last Train");
        String scenes = "/api/movies/" + movieId + "/scenes";
        long inside = id(create(scenes, fields("title", "Inside the train", "number", 2, "timeOfDay", "NIGHT")));
        long station = id(create(scenes, fields("title", "Train station", "number", 1, "timeOfDay", "NIGHT")));
        createShot(inside, "Passenger looking out of the window", 10);
        createShot(station, "Wide shot of empty platform", 8);
        createShot(station, "Close-up on character's face", 4);

        // When the user opens the movie
        JsonNode tree = view("/api/movies/" + movieId + "/tree");

        // Then the whole storyboard comes in one answer, in the order of the story
        assertEquals("The Last Train", tree.get("label").asString());
        JsonNode sceneNodes = tree.get("children");
        assertEquals(List.of("Scene 1: Train station (Night)", "Scene 2: Inside the train (Night)"),
                values(sceneNodes, "label"));
        assertEquals(List.of("Shot 1.1: Wide shot of empty platform", "Shot 1.2: Close-up on character's face"),
                values(sceneNodes.get(0).get("children"), "label"));
        assertEquals(List.of("Shot 2.1: Passenger looking out of the window"),
                values(sceneNodes.get(1).get("children"), "label"));
    }

    @Test
    @DisplayName("REQ-09: a user can view the details of a single shot, including its storyboard frame")
    void viewASingleShot() throws Exception {
        // Given a shot with an image
        long sceneId = createScene(createMovie("Details"), "Scene");
        long shotId = createShot(sceneId, "Wide shot of empty platform", 8, "WIDE", "Gara de Nord");
        byte[] image = TestImages.png();
        json(200, uploadFrame(shotId, "platform.png", "image/png", image));

        // When the user opens the shot
        JsonNode shot = view("/api/shots/" + shotId);

        // Then all its details are there
        assertEquals("1.1", shot.get("code").asString());
        assertEquals("Wide shot of empty platform", shot.get("description").asString());
        assertEquals("WIDE", shot.get("cameraAngle").asString());
        assertEquals(8, shot.get("durationSeconds").asInt());
        assertEquals("Gara de Nord", shot.get("location").asString());
        assertTrue(shot.get("hasFrame").asBoolean());

        // And its frame is exactly the uploaded image
        HttpResponse<byte[]> frame = api.getBytes(shot.get("frameUrl").asString());
        assertEquals(200, frame.statusCode());
        assertEquals("image/png", frame.headers().firstValue("Content-Type").orElseThrow());
        assertArrayEquals(image, frame.body());
    }
}
