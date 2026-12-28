package com.shotboard.validation;

import com.shotboard.ApiClient;
import com.shotboard.ShotBoardApplication;
import com.shotboard.ShotBoardIntegrationTest;
import com.shotboard.TestImages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Validation of the non-functional requirements: REQ-16 ... REQ-19 of {@code docs/VALIDATION_PLAN.md}.
 * (REQ-15, the database on another machine, is validated by the {@code remote} tests; REQ-20, the web interface,
 * by the {@code e2e} tests.)
 */
@ShotBoardIntegrationTest
@Tag("validation")
@DisplayName("Validation: non-functional requirements")
class NonFunctionalValidationTests extends ValidationTestSupport {

    private static final int MAX_FRAME_BYTES = 5 * 1024 * 1024;

    /**
     * Another instance of the application, on its own port, with the MongoDB database of this test.
     */
    private ConfigurableApplicationContext startAnotherInstance() {
        return new SpringApplicationBuilder(ShotBoardApplication.class).profiles("test").run(
                "--server.port=0",
                "--logging.register-shutdown-hook=false",
                "--spring.mongodb.uri=" + environment.getRequiredProperty("spring.mongodb.uri"),
                "--spring.mongodb.database=" + environment.getRequiredProperty("spring.mongodb.database"));
    }

    @Test
    @DisplayName("REQ-16: movies, scenes, shots and images are still there after the application is restarted")
    void theDataSurvivesARestart() throws Exception {
        byte[] image = TestImages.png();
        long movieId;
        long shotId;

        // Given a storyboard created in an application that was then stopped
        try (ConfigurableApplicationContext beforeRestart = startAnotherInstance()) {
            api = new ApiClient(beforeRestart.getEnvironment());
            movieId = createMovie("Persistent");
            shotId = createShot(createScene(movieId, "Scene"), "Still here", 7);
            json(200, uploadFrame(shotId, "f.png", "image/png", image));
        }

        // When the application is started again
        try (ConfigurableApplicationContext afterRestart = startAnotherInstance()) {
            api = new ApiClient(afterRestart.getEnvironment());

            // Then the storyboard is complete, image included
            JsonNode tree = view("/api/movies/" + movieId + "/tree");
            assertEquals("Persistent", tree.get("label").asString());
            assertEquals("Shot 1.1: Still here",
                    tree.get("children").get(0).get("children").get(0).get("label").asString());
            assertArrayEquals(image, api.getBytes(framePath(shotId)).body());

            // And new elements do not take the ids of the old ones
            assertFalse(createMovie("After the restart") <= movieId);
        }
    }

    @Test
    @DisplayName("REQ-17: a storyboard frame is a PNG or JPG image of at most 5 MB")
    void onlySmallPngAndJpgImagesAreAccepted() throws Exception {
        // Given a shot
        long shotId = createShot(createScene(createMovie("Images"), "Scene"), "Shot", 1);

        // Then other files are refused, also when they are renamed, and the shot stays without a frame
        assertError(400, "Only PNG or JPG images are accepted",
                uploadFrame(shotId, "frame.gif", "image/gif", "GIF89a....".getBytes(StandardCharsets.US_ASCII)));
        assertError(400, "Only PNG or JPG images are accepted",
                uploadFrame(shotId, "renamed.png", "image/png", "text".getBytes(StandardCharsets.US_ASCII)));
        assertError(413, "The storyboard frame must be at most 5 MB",
                uploadFrame(shotId, "big.png", "image/png", Arrays.copyOf(TestImages.png(), MAX_FRAME_BYTES + 1)));
        assertFalse(view("/api/shots/" + shotId).get("hasFrame").asBoolean());

        // And PNG, JPG and an image of exactly 5 MB are accepted
        json(200, uploadFrame(shotId, "frame.png", "image/png", TestImages.png()));
        json(200, uploadFrame(shotId, "frame.jpg", "image/jpeg", TestImages.jpg()));
        json(200, uploadFrame(shotId, "limit.png", "image/png", Arrays.copyOf(TestImages.png(), MAX_FRAME_BYTES)));
        assertEquals(MAX_FRAME_BYTES, api.getBytes(framePath(shotId)).body().length);
    }

    @Test
    @DisplayName("REQ-18: a change made by one user is sent right away to the other open browsers")
    void changesAreSentToTheOtherBrowsers() throws Exception {
        // Given a movie, and another browser that listens for changes
        long movieId = createMovie("Live");
        HttpResponse<InputStream> otherBrowser = HttpClient.newHttpClient().sendAsync(
                HttpRequest.newBuilder(URI.create(api.baseUrl() + "/api/events"))
                        .header("Accept", "text/event-stream").build(),
                HttpResponse.BodyHandlers.ofInputStream()).get(10, TimeUnit.SECONDS);
        assertEquals(200, otherBrowser.statusCode());

        try (InputStream events = otherBrowser.body()) {
            CompletableFuture<String> firstChange = CompletableFuture.supplyAsync(() -> firstEvent(events));

            // When the user adds a scene
            long sceneId = createScene(movieId, "New scene");

            // Then the other browser is told what changed, without asking
            JsonNode change = JSON.readTree(firstChange.get(5, TimeUnit.SECONDS));
            assertEquals(movieId, change.get("movieId").asLong());
            assertEquals("scene", change.get("entityType").asString());
            assertEquals("created", change.get("action").asString());
            assertEquals(sceneId, change.get("entityId").asLong());
        }
    }

    private static String firstEvent(InputStream events) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(events, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("data:")) {
                    return line.substring("data:".length());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        throw new AssertionError("The stream of changes ended without any change");
    }

    @Test
    @DisplayName("REQ-19: wrong data is refused with a message that says what to correct, and changes nothing")
    void errorsAreClear() throws Exception {
        // Given a movie with a scene and a shot
        long movieId = createMovie("Errors");
        long sceneId = createScene(movieId, "Scene");
        createShot(sceneId, "Shot", 5);
        String scenes = "/api/movies/" + movieId + "/scenes";
        String shots = "/api/scenes/" + sceneId + "/shots";
        JsonNode before = view("/api/movies/" + movieId + "/tree");

        // When the user sends wrong data, then every answer names the problem
        assertError(400, "Title is required", api.send("PUT", "/api/movies/" + movieId, "{\"title\":\" \"}"));
        assertError(400, "Scene number 1 already exists in this movie",
                api.send("POST", scenes, "{\"title\":\"Again\",\"number\":1}"));
        assertError(400, "Description is required", api.send("POST", shots, "{\"durationSeconds\":5}"));
        assertError(400, "Duration (seconds) must be a positive number",
                api.send("POST", shots, "{\"description\":\"Too short\",\"durationSeconds\":0}"));
        assertError(404, "Movie with id 999999 does not exist", api.send("GET", "/api/movies/999999", null));

        // And the storyboard is the same as before
        assertEquals(before, view("/api/movies/" + movieId + "/tree"));
    }
}
