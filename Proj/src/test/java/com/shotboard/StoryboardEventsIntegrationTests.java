package com.shotboard;

import com.shotboard.observer.Observer;
import com.shotboard.observer.StoryboardChange;
import com.shotboard.observer.StoryboardChangeSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Observer pattern: every change made through the REST API is announced by the {@link StoryboardChangeSubject}
 * and pushed to the browsers listening on {@code GET /api/events}.
 */
@ActiveProfiles("test") // in-memory database, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StoryboardEventsIntegrationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private StoryboardChangeSubject subject;

    private ApiClient api;
    private final HttpClient client = HttpClient.newHttpClient();
    private final List<StoryboardChange> received = new CopyOnWriteArrayList<>();
    private final Observer recorder = received::add;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
        subject.attach(recorder);
    }

    @AfterEach
    void tearDown() {
        subject.detach(recorder);
    }

    private long post(String path, String body) throws Exception {
        HttpResponse<String> created = api.send("POST", path, body);
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    @Test
    void newShotIsPushedToSseObservers() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"SSE movie\"}");
        long sceneId = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"SSE scene\"}");
        int observersBefore = subject.getObserversCount();

        // subscribe to the server-sent events stream, as app.js does with new EventSource("/api/events")
        HttpResponse<InputStream> sse = client.sendAsync(
                HttpRequest.newBuilder(URI.create(api.baseUrl() + "/api/events"))
                        .header("Accept", "text/event-stream").GET().build(),
                HttpResponse.BodyHandlers.ofInputStream()).get(10, TimeUnit.SECONDS);
        assertEquals(200, sse.statusCode());
        assertTrue(sse.headers().firstValue("Content-Type").orElse("").startsWith("text/event-stream"));
        assertTrue(subject.getObserversCount() > observersBefore, "SseObserver was not attached");

        CompletableFuture<String> firstEvent = CompletableFuture.supplyAsync(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(sse.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data:")) {
                        return line.substring("data:".length());
                    }
                }
                return null;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        long shotId = post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"Pushed\",\"durationSeconds\":3}");

        String data = firstEvent.get(10, TimeUnit.SECONDS);
        assertNotNull(data);
        assertTrue(data.contains("\"movieId\":" + movieId), data);
        assertTrue(data.contains("\"entityType\":\"shot\""), data);
        assertTrue(data.contains("\"action\":\"created\""), data);
        assertTrue(data.contains("\"entityId\":" + shotId), data);
    }

    @Test
    void everyChangeOfTheStoryboardNotifiesTheObservers() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Observed\"}");
        long sceneId = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Scene\"}");
        long shotId = post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"Shot\",\"durationSeconds\":4}");
        assertEquals(200, api.send("PUT", "/api/movies/" + movieId, "{\"title\":\"Observed 2\"}").statusCode());
        assertEquals(200, api.send("PUT", "/api/scenes/" + sceneId, "{\"title\":\"Scene 2\"}").statusCode());
        assertEquals(200, api.send("PUT", "/api/shots/" + shotId,
                "{\"description\":\"Shot 2\",\"durationSeconds\":5}").statusCode());
        assertEquals(200, api.upload("/api/shots/" + shotId + "/frame", "file", "f.png", "image/png",
                TestImages.png()).statusCode());
        assertEquals(204, api.send("DELETE", "/api/shots/" + shotId + "/frame", null).statusCode());
        assertEquals(204, api.send("DELETE", "/api/shots/" + shotId, null).statusCode());
        assertEquals(204, api.send("DELETE", "/api/scenes/" + sceneId, null).statusCode());
        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());

        assertEquals(List.of(
                new StoryboardChange(movieId, "movie", "created", movieId),
                new StoryboardChange(movieId, "scene", "created", sceneId),
                new StoryboardChange(movieId, "shot", "created", shotId),
                new StoryboardChange(movieId, "movie", "updated", movieId),
                new StoryboardChange(movieId, "scene", "updated", sceneId),
                new StoryboardChange(movieId, "shot", "updated", shotId),
                new StoryboardChange(movieId, "frame", "updated", shotId),
                new StoryboardChange(movieId, "frame", "deleted", shotId),
                new StoryboardChange(movieId, "shot", "deleted", shotId),
                new StoryboardChange(movieId, "scene", "deleted", sceneId),
                new StoryboardChange(movieId, "movie", "deleted", movieId)), received);
        assertEquals(received.getLast(), subject.getLastChange());
    }

    @Test
    void failedChangesAreNotAnnounced() throws Exception {
        assertEquals(400, api.send("POST", "/api/movies", "{\"title\":\"  \"}").statusCode());
        assertEquals(404, api.send("DELETE", "/api/scenes/999999", null).statusCode());
        assertEquals(404, api.send("DELETE", "/api/shots/999999", null).statusCode());

        assertTrue(received.isEmpty(), received.toString());
    }

    @Test
    void webInterfaceFilesAreServed() throws Exception {
        HttpResponse<String> index = api.send("GET", "/", null);
        assertEquals(200, index.statusCode());
        assertTrue(index.body().contains("js/app.js"), index.body());

        HttpResponse<String> script = api.send("GET", "/js/app.js", null);
        assertEquals(200, script.statusCode());
        assertTrue(script.body().contains("new EventSource('/api/events')"));
        assertEquals(200, api.send("GET", "/js/api.js", null).statusCode());
        assertEquals(200, api.send("GET", "/css/style.css", null).statusCode());
    }
}
