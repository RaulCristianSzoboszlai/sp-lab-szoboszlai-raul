package com.shotboard;

import com.shotboard.storage.FrameStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests of the shot endpoints and of the storyboard frame upload / download / cleanup.
 */
@ActiveProfiles("test") // in-memory database + temporary upload folder, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShotsControllerIntegrationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private FrameStorage frameStorage;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
    }

    private long createMovie() throws Exception {
        return ApiClient.idFromLocation(api.send("POST", "/api/movies", "{\"title\":\"The Last Train\"}"));
    }

    private long createScene(long movieId) throws Exception {
        return ApiClient.idFromLocation(api.send("POST", "/api/movies/" + movieId + "/scenes",
                "{\"title\":\"Train station\",\"timeOfDay\":\"NIGHT\"}"));
    }

    private HttpResponse<String> createShot(long sceneId, String body) throws Exception {
        return api.send("POST", "/api/scenes/" + sceneId + "/shots", body);
    }

    private long createShot(long sceneId) throws Exception {
        HttpResponse<String> created = createShot(sceneId,
                "{\"description\":\"Wide shot of empty platform\",\"cameraAngle\":\"WIDE\",\"durationSeconds\":8}");
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    private Path frameFile(String filename) {
        return frameStorage.getRoot().resolve(filename);
    }

    @Test
    void fullCrudOnShots() throws Exception {
        long sceneId = createScene(createMovie());

        // CREATE
        HttpResponse<String> created = createShot(sceneId, """
                {
                  "description": "Close-up on character's face",
                  "dialogue": "I'm too late...",
                  "cameraAngle": "CLOSE_UP",
                  "durationSeconds": 4,
                  "location": " Gara de Nord ",
                  "frameImage": "../../evil.png"
                }
                """);
        assertEquals(201, created.statusCode(), created.body());
        String json = created.body();
        assertTrue(json.contains("\"number\":1"), json);
        assertTrue(json.contains("\"code\":\"1.1\""), json);
        assertTrue(json.contains("\"cameraAngle\":\"CLOSE_UP\""), json);
        assertTrue(json.contains("\"durationSeconds\":4"), json);
        assertTrue(json.contains("\"location\":\"Gara de Nord\""), json);
        assertTrue(json.contains("\"dialogue\":\"I'm too late...\""), json);
        assertTrue(json.contains("\"sceneId\":" + sceneId), json);
        assertTrue(json.contains("\"frameImage\":null"), json); // read-only: cannot be set by the client
        assertTrue(json.contains("\"hasFrame\":false"), json);
        assertTrue(json.contains("\"frameUrl\":null"), json);
        assertFalse(json.contains("\"scene\":"), json);
        long shotId = ApiClient.idFromLocation(created);

        // second shot gets the next number; the scene reports 2 shots
        assertTrue(createShot(sceneId, "{\"description\":\"Train leaving\",\"durationSeconds\":6}")
                .body().contains("\"code\":\"1.2\""));
        assertTrue(api.send("GET", "/api/scenes/" + sceneId, null).body().contains("\"shotCount\":2"));

        // READ
        HttpResponse<String> list = api.send("GET", "/api/scenes/" + sceneId + "/shots", null);
        assertEquals(200, list.statusCode());
        assertTrue(list.body().indexOf("Close-up on") < list.body().indexOf("Train leaving"), list.body());
        assertEquals(200, api.send("GET", "/api/shots/" + shotId, null).statusCode());

        // UPDATE
        HttpResponse<String> updated = api.send("PUT", "/api/shots/" + shotId,
                "{\"description\":\"Extreme close-up\",\"cameraAngle\":\"EXTREME_CLOSE_UP\",\"durationSeconds\":3}");
        assertEquals(200, updated.statusCode(), updated.body());
        assertTrue(updated.body().contains("\"cameraAngle\":\"EXTREME_CLOSE_UP\""), updated.body());
        assertTrue(updated.body().contains("\"number\":1"), updated.body());
        assertTrue(updated.body().contains("\"location\":null"), updated.body());

        // DELETE
        assertEquals(204, api.send("DELETE", "/api/shots/" + shotId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotId, null).statusCode());
        assertTrue(api.send("GET", "/api/scenes/" + sceneId, null).body().contains("\"shotCount\":1"));
    }

    @Test
    void invalidShotDataIsRejected() throws Exception {
        long sceneId = createScene(createMovie());
        assertEquals(400, createShot(sceneId, "{\"description\":\"No duration\"}").statusCode());
        assertEquals(400, createShot(sceneId, "{\"description\":\"Zero\",\"durationSeconds\":0}").statusCode());
        assertEquals(400, createShot(sceneId, "{\"description\":\"Negative\",\"durationSeconds\":-5}").statusCode());
        assertEquals(400, createShot(sceneId, "{\"description\":\"Too long\",\"durationSeconds\":86401}").statusCode());
        assertEquals(400, createShot(sceneId, "{\"description\":\" \",\"durationSeconds\":5}").statusCode());
        assertEquals(400, createShot(sceneId, "{\"description\":\"Dutch\",\"durationSeconds\":5,\"cameraAngle\":\"DUTCH\"}").statusCode());

        createShot(sceneId);
        HttpResponse<String> duplicate = createShot(sceneId, "{\"description\":\"Dup\",\"durationSeconds\":5,\"number\":1}");
        assertEquals(400, duplicate.statusCode(), duplicate.body());
        assertTrue(duplicate.body().contains("Shot number 1 already exists in this scene"), duplicate.body());
    }

    @Test
    void unknownSceneOrShotReturns404() throws Exception {
        assertEquals(404, api.send("GET", "/api/scenes/999999/shots", null).statusCode());
        assertEquals(404, createShot(999999, "{\"description\":\"x\",\"durationSeconds\":5}").statusCode());
        assertEquals(404, api.send("DELETE", "/api/shots/999999", null).statusCode());
        assertEquals(404, api.getBytes("/api/shots/999999/frame").statusCode());
        assertEquals(404, api.upload("/api/shots/999999/frame", "file", "a.png", "image/png", TestImages.png()).statusCode());
    }

    @Test
    void uploadAndDownloadFrame() throws Exception {
        long shotId = createShot(createScene(createMovie()));
        assertEquals(404, api.getBytes("/api/shots/" + shotId + "/frame").statusCode()); // no frame yet

        byte[] png = TestImages.png();
        HttpResponse<String> uploaded = api.upload("/api/shots/" + shotId + "/frame", "file",
                "../../../etc/passwd.png", "image/png", png);
        assertEquals(200, uploaded.statusCode(), uploaded.body());
        assertTrue(uploaded.body().contains("\"frameImage\":\"shot-" + shotId + ".png\""), uploaded.body());
        assertTrue(uploaded.body().contains("\"hasFrame\":true"), uploaded.body());
        assertTrue(uploaded.body().contains("\"frameUrl\":\"/api/shots/" + shotId + "/frame\""), uploaded.body());
        assertTrue(Files.exists(frameFile("shot-" + shotId + ".png")));

        HttpResponse<byte[]> frame = api.getBytes("/api/shots/" + shotId + "/frame");
        assertEquals(200, frame.statusCode());
        assertEquals("image/png", frame.headers().firstValue("Content-Type").orElseThrow());
        assertArrayEquals(png, frame.body());

        // the browser's cached copy is still current -> 304, no body
        String lastModified = frame.headers().firstValue("Last-Modified").orElseThrow();
        HttpResponse<byte[]> notModified = api.getBytes("/api/shots/" + shotId + "/frame",
                "If-Modified-Since", lastModified);
        assertEquals(304, notModified.statusCode());
        assertEquals(0, notModified.body().length);

        // replacing the PNG with a JPG removes the old file
        byte[] jpg = TestImages.jpg();
        HttpResponse<String> replaced = api.upload("/api/shots/" + shotId + "/frame", "file", "frame.jpg", "image/jpeg", jpg);
        assertEquals(200, replaced.statusCode(), replaced.body());
        assertTrue(replaced.body().contains("\"frameImage\":\"shot-" + shotId + ".jpg\""), replaced.body());
        assertFalse(Files.exists(frameFile("shot-" + shotId + ".png")));
        HttpResponse<byte[]> jpgFrame = api.getBytes("/api/shots/" + shotId + "/frame");
        assertEquals("image/jpeg", jpgFrame.headers().firstValue("Content-Type").orElseThrow());
        assertArrayEquals(jpg, jpgFrame.body());

        // updating the shot keeps its frame
        api.send("PUT", "/api/shots/" + shotId, "{\"description\":\"Edited\",\"durationSeconds\":9}");
        assertTrue(api.send("GET", "/api/shots/" + shotId, null).body().contains("\"hasFrame\":true"));

        // DELETE the frame only
        assertEquals(204, api.send("DELETE", "/api/shots/" + shotId + "/frame", null).statusCode());
        assertFalse(Files.exists(frameFile("shot-" + shotId + ".jpg")));
        assertEquals(404, api.getBytes("/api/shots/" + shotId + "/frame").statusCode());
        assertEquals(404, api.send("DELETE", "/api/shots/" + shotId + "/frame", null).statusCode());
    }

    @Test
    void invalidFramesAreRejected() throws Exception {
        long shotId = createShot(createScene(createMovie()));
        String path = "/api/shots/" + shotId + "/frame";

        // text pretending to be an image (checked by the file signature, not by the name)
        HttpResponse<String> fake = api.upload(path, "file", "fake.png", "image/png", "hello".getBytes());
        assertEquals(400, fake.statusCode(), fake.body());
        // unsupported type
        assertEquals(400, api.upload(path, "file", "frame.gif", "image/gif", "GIF89a....".getBytes()).statusCode());
        // empty file
        assertEquals(400, api.upload(path, "file", "empty.png", "image/png", new byte[0]).statusCode());
        // wrong field name
        assertEquals(400, api.upload(path, "image", "frame.png", "image/png", TestImages.png()).statusCode());

        // larger than 5 MB
        byte[] png = TestImages.png();
        byte[] big = new byte[5 * 1024 * 1024 + 1024];
        System.arraycopy(png, 0, big, 0, png.length);
        HttpResponse<String> tooLarge = api.upload(path, "file", "big.png", "image/png", big);
        assertEquals(413, tooLarge.statusCode(), tooLarge.body());

        assertTrue(api.send("GET", "/api/shots/" + shotId, null).body().contains("\"hasFrame\":false"));
    }

    @Test
    void deletingASceneOrMovieDeletesTheFrameFiles() throws Exception {
        long movieId = createMovie();
        long sceneId = createScene(movieId);
        long shotInScene = createShot(sceneId);
        long otherSceneId = createScene(movieId);
        long shotInOtherScene = createShot(otherSceneId);
        api.upload("/api/shots/" + shotInScene + "/frame", "file", "a.png", "image/png", TestImages.png());
        api.upload("/api/shots/" + shotInOtherScene + "/frame", "file", "b.jpg", "image/jpeg", TestImages.jpg());
        Path first = frameFile("shot-" + shotInScene + ".png");
        Path second = frameFile("shot-" + shotInOtherScene + ".jpg");
        assertTrue(Files.exists(first) && Files.exists(second));

        assertEquals(204, api.send("DELETE", "/api/scenes/" + sceneId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotInScene, null).statusCode());
        assertFalse(Files.exists(first));
        assertTrue(Files.exists(second));

        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotInOtherScene, null).statusCode());
        assertFalse(Files.exists(second));
    }
}
