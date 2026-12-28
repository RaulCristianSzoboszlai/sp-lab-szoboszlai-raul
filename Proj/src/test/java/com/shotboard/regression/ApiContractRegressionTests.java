package com.shotboard.regression;

import com.shotboard.ApiClient;
import com.shotboard.ShotBoardIntegrationTest;
import com.shotboard.TestImages;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Non-regression tests of the REST API contract, through HTTP only: status codes and exact error messages of
 * invalid requests, response headers, automatic numbering and renumbering, cascade delete and the storyboard
 * frame upload / replace / delete. Together with {@link GoldenMasterRegressionTests} they must pass unchanged
 * whatever database the application uses.
 */
@ShotBoardIntegrationTest
@Tag("regression")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApiContractRegressionTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String UNKNOWN = "999999";

    @Autowired
    private Environment environment;

    private ApiClient api;
    private RegressionFixture fixture;

    @BeforeAll
    void buildFixture() throws Exception {
        api = new ApiClient(environment);
        fixture = RegressionFixture.build(api);
    }

    // ------------------------------------------------------------------ invalid requests

    private static Arguments request(String description, String method, String path, String body,
                                     int status, String error) {
        return Arguments.of(description, method, path, body, status, error);
    }

    /**
     * description, method, path, body, expected status, expected {@code error} message
     * (null when the error is produced by Spring itself, not by ShotBoard: only the status is checked).
     * Placeholders such as {@code {shot:1.1}} are replaced with the ids of the fixture.
     */
    static Stream<Arguments> invalidRequests() {
        String s256 = "x".repeat(256);
        String s2001 = "x".repeat(2001);
        String s4001 = "x".repeat(4001);
        return Stream.of(
                // movies
                request("movie without title", "POST", "/api/movies", "{\"genre\":\"Drama\"}", 400, "Title is required"),
                request("movie with blank title", "POST", "/api/movies", "{\"title\":\"   \"}", 400, "Title is required"),
                request("movie title too long", "POST", "/api/movies", "{\"title\":\"" + s256 + "\"}", 400,
                        "Title must have at most 255 characters"),
                request("movie genre too long", "POST", "/api/movies", "{\"title\":\"T\",\"genre\":\"" + s256 + "\"}", 400,
                        "Genre must have at most 255 characters"),
                request("movie director too long", "POST", "/api/movies", "{\"title\":\"T\",\"director\":\"" + s256 + "\"}",
                        400, "Director must have at most 255 characters"),
                request("movie description too long", "POST", "/api/movies",
                        "{\"title\":\"T\",\"description\":\"" + s2001 + "\"}", 400,
                        "Description must have at most 2000 characters"),
                request("update movie with blank title", "PUT", "/api/movies/{movie}", "{\"title\":\"\"}", 400,
                        "Title is required"),
                request("malformed JSON", "POST", "/api/movies", "{\"title\":", 400, null),
                request("JSON array instead of an object", "POST", "/api/movies", "[]", 400, null),
                request("non-numeric movie id", "GET", "/api/movies/abc", null, 400, null),
                request("get unknown movie", "GET", "/api/movies/" + UNKNOWN, null, 404,
                        "Movie with id 999999 does not exist"),
                request("update unknown movie (existence is checked before the data)", "PUT", "/api/movies/" + UNKNOWN,
                        "{\"title\":\"\"}", 404, "Movie with id 999999 does not exist"),
                request("delete unknown movie", "DELETE", "/api/movies/" + UNKNOWN, null, 404,
                        "Movie with id 999999 does not exist"),
                request("tree of unknown movie", "GET", "/api/movies/" + UNKNOWN + "/tree", null, 404,
                        "Movie with id 999999 does not exist"),
                request("summary of unknown movie", "GET", "/api/movies/" + UNKNOWN + "/summary", null, 404,
                        "Movie with id 999999 does not exist"),

                // scenes
                request("scenes of unknown movie", "GET", "/api/movies/" + UNKNOWN + "/scenes", null, 404,
                        "Movie with id 999999 does not exist"),
                request("scene in unknown movie", "POST", "/api/movies/" + UNKNOWN + "/scenes", "{\"title\":\"S\"}", 404,
                        "Movie with id 999999 does not exist"),
                request("scene without title", "POST", "/api/movies/{movie}/scenes", "{\"timeOfDay\":\"DAY\"}", 400,
                        "Title is required"),
                request("scene title too long", "POST", "/api/movies/{movie}/scenes", "{\"title\":\"" + s256 + "\"}", 400,
                        "Title must have at most 255 characters"),
                request("scene description too long", "POST", "/api/movies/{movie}/scenes",
                        "{\"title\":\"S\",\"description\":\"" + s2001 + "\"}", 400,
                        "Description must have at most 2000 characters"),
                request("scene number 0", "POST", "/api/movies/{movie}/scenes", "{\"title\":\"S\",\"number\":0}", 400,
                        "Scene number must be a positive number"),
                request("negative scene number", "POST", "/api/movies/{movie}/scenes", "{\"title\":\"S\",\"number\":-1}",
                        400, "Scene number must be a positive number"),
                request("duplicate scene number", "POST", "/api/movies/{movie}/scenes", "{\"title\":\"S\",\"number\":1}",
                        400, "Scene number 1 already exists in this movie"),
                request("renumber a scene to a taken number", "PUT", "/api/scenes/{scene:2}",
                        "{\"title\":\"S\",\"number\":3}", 400, "Scene number 3 already exists in this movie"),
                request("unknown time of day", "POST", "/api/movies/{movie}/scenes",
                        "{\"title\":\"S\",\"timeOfDay\":\"DUSK\"}", 400, null),
                request("get unknown scene", "GET", "/api/scenes/" + UNKNOWN, null, 404,
                        "Scene with id 999999 does not exist"),
                request("update unknown scene", "PUT", "/api/scenes/" + UNKNOWN, "{\"title\":\"S\"}", 404,
                        "Scene with id 999999 does not exist"),
                request("delete unknown scene", "DELETE", "/api/scenes/" + UNKNOWN, null, 404,
                        "Scene with id 999999 does not exist"),

                // shots
                request("shots of unknown scene", "GET", "/api/scenes/" + UNKNOWN + "/shots", null, 404,
                        "Scene with id 999999 does not exist"),
                request("shot in unknown scene", "POST", "/api/scenes/" + UNKNOWN + "/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5}", 404, "Scene with id 999999 does not exist"),
                request("shot without description", "POST", "/api/scenes/{scene:1}/shots", "{\"durationSeconds\":5}", 400,
                        "Description is required"),
                request("shot with blank description", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\" \",\"durationSeconds\":5}", 400, "Description is required"),
                request("shot description too long", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"" + s2001 + "\",\"durationSeconds\":5}", 400,
                        "Description must have at most 2000 characters"),
                request("shot dialogue too long", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"dialogue\":\"" + s4001 + "\"}", 400,
                        "Dialogue must have at most 4000 characters"),
                request("shot location too long", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"location\":\"" + s256 + "\"}", 400,
                        "Location must have at most 255 characters"),
                request("shot without duration", "POST", "/api/scenes/{scene:1}/shots", "{\"description\":\"D\"}", 400,
                        "Duration (seconds) must be a positive number"),
                request("shot duration 0", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":0}", 400, "Duration (seconds) must be a positive number"),
                request("negative shot duration", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":-5}", 400,
                        "Duration (seconds) must be a positive number"),
                request("shot duration over one day", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":86401}", 400, "Duration (seconds) must be at most 86400"),
                request("unknown camera angle", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"cameraAngle\":\"DUTCH\"}", 400, null),
                request("shot number 0", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"number\":0}", 400,
                        "Shot number must be a positive number"),
                request("duplicate shot number", "POST", "/api/scenes/{scene:1}/shots",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"number\":1}", 400,
                        "Shot number 1 already exists in this scene"),
                request("renumber a shot to a taken number", "PUT", "/api/shots/{shot:1.1}",
                        "{\"description\":\"D\",\"durationSeconds\":5,\"number\":2}", 400,
                        "Shot number 2 already exists in this scene"),
                request("update shot with invalid duration", "PUT", "/api/shots/{shot:1.1}",
                        "{\"description\":\"D\",\"durationSeconds\":0}", 400, "Duration (seconds) must be a positive number"),
                request("get unknown shot", "GET", "/api/shots/" + UNKNOWN, null, 404, "Shot with id 999999 does not exist"),
                request("update unknown shot", "PUT", "/api/shots/" + UNKNOWN, "{\"description\":\"D\"}", 404,
                        "Shot with id 999999 does not exist"),
                request("delete unknown shot", "DELETE", "/api/shots/" + UNKNOWN, null, 404,
                        "Shot with id 999999 does not exist"),

                // storyboard frames
                request("frame of a shot without frame", "GET", "/api/shots/{shot:1.1}/frame", null, 404,
                        "Shot with id {shot:1.1} has no storyboard frame"),
                request("delete the frame of a shot without frame", "DELETE", "/api/shots/{shot:1.1}/frame", null, 404,
                        "Shot with id {shot:1.1} has no storyboard frame"),
                request("frame of unknown shot", "GET", "/api/shots/" + UNKNOWN + "/frame", null, 404,
                        "Shot with id 999999 does not exist"),
                request("delete the frame of unknown shot", "DELETE", "/api/shots/" + UNKNOWN + "/frame", null, 404,
                        "Shot with id 999999 does not exist"));
    }

    @ParameterizedTest(name = "{0}: {1} {2} -> {4}")
    @MethodSource("invalidRequests")
    void invalidRequestIsRejected(String description, String method, String path, String body,
                                  int status, String error) throws Exception {
        HttpResponse<String> response = api.send(method, fixture.resolve(path), body);

        assertEquals(status, response.statusCode(), response.body());
        if (error != null) {
            assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
            assertEquals(JSON.createObjectNode().put("error", fixture.resolve(error)), JSON.readTree(response.body()));
        }
    }

    private static byte[] png() {
        try {
            return TestImages.png();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * description, shot, form field, filename, declared type, content, expected status, expected error message.
     */
    static Stream<Arguments> invalidUploads() {
        byte[] tooLarge = new byte[5 * 1024 * 1024 + 1024];
        System.arraycopy(png(), 0, tooLarge, 0, png().length);
        String typeError = "Only PNG or JPG images are accepted";
        return Stream.of(
                Arguments.of("text renamed to .png", "{shot:1.1}", "file", "fake.png", "image/png",
                        "hello".getBytes(), 400, typeError),
                Arguments.of("GIF image", "{shot:1.1}", "file", "frame.gif", "image/gif", "GIF89a....".getBytes(), 400,
                        typeError),
                Arguments.of("PNG declared as text", "{shot:1.1}", "file", "frame.png", "text/plain", png(), 400,
                        typeError),
                Arguments.of("empty file", "{shot:1.1}", "file", "empty.png", "image/png", new byte[0], 400,
                        "The storyboard frame file is empty"),
                Arguments.of("wrong form field", "{shot:1.1}", "image", "frame.png", "image/png", png(), 400,
                        "Send the image as multipart/form-data in a field named 'file'"),
                Arguments.of("larger than 5 MB", "{shot:1.1}", "file", "big.png", "image/png", tooLarge, 413,
                        "The storyboard frame must be at most 5 MB"),
                Arguments.of("unknown shot", UNKNOWN, "file", "frame.png", "image/png", png(), 404,
                        "Shot with id 999999 does not exist"));
    }

    @ParameterizedTest(name = "{0} -> {6}")
    @MethodSource("invalidUploads")
    void invalidUploadIsRejected(String description, String shot, String field, String filename, String type,
                                 byte[] content, int status, String error) throws Exception {
        HttpResponse<String> response = api.upload("/api/shots/" + fixture.resolve(shot) + "/frame",
                field, filename, type, content);

        assertEquals(status, response.statusCode(), response.body());
        assertEquals(JSON.createObjectNode().put("error", error), JSON.readTree(response.body()));
    }

    @Test
    void invalidRequestsChangeNothing() throws Exception {
        List<String> before = snapshot();

        for (Arguments arguments : invalidRequests().toList()) {
            Object[] a = arguments.get();
            api.send((String) a[1], fixture.resolve((String) a[2]), (String) a[3]);
        }
        for (Arguments arguments : invalidUploads().toList()) {
            Object[] a = arguments.get();
            api.upload("/api/shots/" + fixture.resolve((String) a[1]) + "/frame",
                    (String) a[2], (String) a[3], (String) a[4], (byte[]) a[5]);
        }

        assertEquals(before, snapshot());
    }

    private List<String> snapshot() throws Exception {
        List<String> bodies = new ArrayList<>();
        for (String path : List.of("/api/movies", "/api/movies/{movie}/tree", "/api/movies/{movie:empty}/tree")) {
            bodies.add(api.send("GET", fixture.resolve(path), null).body());
        }
        return bodies;
    }

    // ------------------------------------------------------------------ headers

    @Test
    void createdResourcesReturnTheirLocation() throws Exception {
        HttpResponse<String> movie = api.send("POST", "/api/movies", "{\"title\":\"Headers\"}");
        assertEquals(201, movie.statusCode());
        long movieId = ApiClient.jsonNumber(movie.body(), "id");
        assertEquals("/api/movies/" + movieId, movie.headers().firstValue("Location").orElseThrow());
        assertEquals("application/json", movie.headers().firstValue("Content-Type").orElseThrow());

        HttpResponse<String> scene = api.send("POST", "/api/movies/" + movieId + "/scenes", "{\"title\":\"S\"}");
        long sceneId = ApiClient.jsonNumber(scene.body(), "id");
        assertEquals("/api/scenes/" + sceneId, scene.headers().firstValue("Location").orElseThrow());

        HttpResponse<String> shot = api.send("POST", "/api/scenes/" + sceneId + "/shots",
                "{\"description\":\"D\",\"durationSeconds\":5}");
        long shotId = ApiClient.jsonNumber(shot.body(), "id");
        assertEquals("/api/shots/" + shotId, shot.headers().firstValue("Location").orElseThrow());

        HttpResponse<String> deleted = api.send("DELETE", "/api/movies/" + movieId, null);
        assertEquals(204, deleted.statusCode());
        assertEquals("", deleted.body());
    }

    @Test
    void putReplacesEveryEditableField() throws Exception {
        long movieId = ApiClient.idFromLocation(api.send("POST", "/api/movies",
                "{\"title\":\"Full\",\"genre\":\"Drama\",\"director\":\"D\",\"description\":\"Desc\"}"));

        JsonNode updated = JSON.readTree(api.send("PUT", "/api/movies/" + movieId, "{\"title\":\"Only title\"}").body());

        assertEquals("Only title", updated.get("title").asString());
        assertTrue(updated.get("genre").isNull());
        assertTrue(updated.get("director").isNull());
        assertTrue(updated.get("description").isNull());
        api.send("DELETE", "/api/movies/" + movieId, null);
    }

    // ------------------------------------------------------------------ numbering

    private long post(String path, String body) throws Exception {
        HttpResponse<String> created = api.send("POST", path, body);
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    private JsonNode getJson(String path) throws Exception {
        HttpResponse<String> response = api.send("GET", path, null);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private static List<String> values(JsonNode array, String property) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.get(property).asString()));
        return values;
    }

    @Test
    void scenesAndShotsAreNumberedAndRenumbered() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Numbering\"}");
        String scenes = "/api/movies/" + movieId + "/scenes";
        post(scenes, "{\"title\":\"A\"}");                       // 1 (first)
        post(scenes, "{\"title\":\"B\",\"number\":5}");          // 5 (explicit)
        long c = post(scenes, "{\"title\":\"C\"}");              // 6 (last + 1)
        post(scenes, "{\"title\":\"D\",\"number\":3}");          // 3 (fills a gap)
        assertEquals(List.of("1", "3", "5", "6"), values(getJson(scenes), "number"));
        assertEquals(List.of("A", "D", "B", "C"), values(getJson(scenes), "title"));

        // renumbering scene C moves it in the list; keeping its own number is allowed
        assertEquals(2, getJsonAfterPut("/api/scenes/" + c, "{\"title\":\"C\",\"number\":2}").get("number").asInt());
        assertEquals(2, getJsonAfterPut("/api/scenes/" + c, "{\"title\":\"C\",\"number\":2}").get("number").asInt());
        assertEquals(List.of("A", "C", "D", "B"), values(getJson(scenes), "title"));

        // the codes of the shots follow the number of their scene
        String shots = "/api/scenes/" + c + "/shots";
        long first = post(shots, "{\"description\":\"First\",\"durationSeconds\":1}");
        post(shots, "{\"description\":\"Second\",\"durationSeconds\":1}");
        assertEquals(List.of("2.1", "2.2"), values(getJson(shots), "code"));
        getJsonAfterPut("/api/scenes/" + c, "{\"title\":\"C\",\"number\":4}");
        assertEquals(List.of("4.1", "4.2"), values(getJson(shots), "code"));
        assertEquals("Shot 4.1: First", getJson("/api/movies/" + movieId + "/tree")
                .get("children").get(2).get("children").get(0).get("label").asString());

        // renumbering a shot moves it in the list; the next shot gets last + 1
        getJsonAfterPut("/api/shots/" + first, "{\"description\":\"First\",\"durationSeconds\":1,\"number\":7}");
        assertEquals(List.of("4.2", "4.7"), values(getJson(shots), "code"));
        assertEquals("4.8", JSON.readTree(api.send("POST", shots, "{\"description\":\"Third\",\"durationSeconds\":1}")
                .body()).get("code").asString());

        // the same numbers are free in another movie / scene
        long other = post("/api/movies", "{\"title\":\"Other\"}");
        long otherScene = post("/api/movies/" + other + "/scenes", "{\"title\":\"A\",\"number\":4}");
        post("/api/scenes/" + otherScene + "/shots", "{\"description\":\"D\",\"durationSeconds\":1,\"number\":7}");

        api.send("DELETE", "/api/movies/" + movieId, null);
        api.send("DELETE", "/api/movies/" + other, null);
    }

    private JsonNode getJsonAfterPut(String path, String body) throws Exception {
        HttpResponse<String> response = api.send("PUT", path, body);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    // ------------------------------------------------------------------ cascade delete

    @Test
    void deletingCascadesThroughTheTree() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Cascade\"}");
        long sceneA = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"A\"}");
        long sceneB = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"B\"}");
        long shotA1 = post("/api/scenes/" + sceneA + "/shots", "{\"description\":\"A1\",\"durationSeconds\":1}");
        long shotA2 = post("/api/scenes/" + sceneA + "/shots", "{\"description\":\"A2\",\"durationSeconds\":2}");
        long shotB1 = post("/api/scenes/" + sceneB + "/shots", "{\"description\":\"B1\",\"durationSeconds\":3}");
        assertEquals(200, api.upload("/api/shots/" + shotA2 + "/frame", "file", "a.png", "image/png", png()).statusCode());
        assertEquals(200, api.upload("/api/shots/" + shotB1 + "/frame", "file", "b.jpg", "image/jpeg",
                TestImages.jpg()).statusCode());

        // a shot
        assertEquals(204, api.send("DELETE", "/api/shots/" + shotA1, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotA1, null).statusCode());
        assertEquals(1, getJson("/api/scenes/" + sceneA).get("shotCount").asInt());

        // a scene, with its shots and frames; the other scene is untouched
        assertEquals(204, api.send("DELETE", "/api/scenes/" + sceneA, null).statusCode());
        assertEquals(404, api.send("GET", "/api/scenes/" + sceneA, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotA2, null).statusCode());
        assertEquals(404, api.getBytes("/api/shots/" + shotA2 + "/frame").statusCode());
        assertEquals(200, api.getBytes("/api/shots/" + shotB1 + "/frame").statusCode());
        assertEquals(1, getJson("/api/movies/" + movieId).get("sceneCount").asInt());
        JsonNode remaining = getJson("/api/movies/" + movieId + "/tree").get("children");
        assertEquals(List.of("Scene 2: B"), values(remaining, "label"));
        assertEquals(List.of("Shot 2.1: B1"), values(remaining.get(0).get("children"), "label"));

        // the movie, with everything below it
        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/scenes/" + sceneB, null).statusCode());
        assertEquals(404, api.send("GET", "/api/shots/" + shotB1, null).statusCode());
        assertEquals(404, api.getBytes("/api/shots/" + shotB1 + "/frame").statusCode());
        assertFalse(values(getJson("/api/movies"), "title").contains("Cascade"));

        // the fixture is untouched
        assertEquals(3, getJson("/api/movies/" + fixture.movieId()).get("sceneCount").asInt());
    }

    // ------------------------------------------------------------------ storyboard frames

    @Test
    void frameIsUploadedReplacedAndDeleted() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Frames\"}");
        long sceneId = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"S\"}");
        long shotId = post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"D\",\"durationSeconds\":5}");
        String frame = "/api/shots/" + shotId + "/frame";

        // upload a PNG
        JsonNode uploaded = JSON.readTree(api.upload(frame, "file", "../../x.png", "image/png", png()).body());
        assertEquals("shot-" + shotId + ".png", uploaded.get("frameImage").asString());
        assertTrue(uploaded.get("hasFrame").asBoolean());
        assertEquals(frame, uploaded.get("frameUrl").asString());

        HttpResponse<byte[]> image = api.getBytes(frame);
        assertEquals(200, image.statusCode());
        assertEquals("image/png", image.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("no-cache", image.headers().firstValue("Cache-Control").orElseThrow());
        assertArrayEquals(png(), image.body());

        // conditional GET: 304 while the cached copy is current, 200 when it is older
        String lastModified = image.headers().firstValue("Last-Modified").orElseThrow();
        HttpResponse<byte[]> notModified = api.getBytes(frame, "If-Modified-Since", lastModified);
        assertEquals(304, notModified.statusCode());
        assertEquals(0, notModified.body().length);
        assertEquals(200, api.getBytes(frame, "If-Modified-Since", "Sat, 01 Jan 2000 00:00:00 GMT").statusCode());

        // replace it with a JPG
        byte[] jpg = TestImages.jpg();
        JsonNode replaced = JSON.readTree(api.upload(frame, "file", "frame.jpg", "image/jpeg", jpg).body());
        assertEquals("shot-" + shotId + ".jpg", replaced.get("frameImage").asString());
        HttpResponse<byte[]> jpgImage = api.getBytes(frame);
        assertEquals("image/jpeg", jpgImage.headers().firstValue("Content-Type").orElseThrow());
        assertArrayEquals(jpg, jpgImage.body());

        // the file signature wins over the declared type: PNG bytes sent as image/jpeg are stored as PNG
        JsonNode signature = JSON.readTree(api.upload(frame, "file", "frame.jpg", "image/jpeg", png()).body());
        assertEquals("shot-" + shotId + ".png", signature.get("frameImage").asString());
        assertEquals("image/png", api.getBytes(frame).headers().firstValue("Content-Type").orElseThrow());

        // editing the shot keeps the frame; the tree shows it
        JsonNode edited = getJsonAfterPut("/api/shots/" + shotId, "{\"description\":\"Edited\",\"durationSeconds\":9}");
        assertEquals("shot-" + shotId + ".png", edited.get("frameImage").asString());
        JsonNode details = getJson("/api/movies/" + movieId + "/tree")
                .get("children").get(0).get("children").get(0).get("details");
        assertTrue(details.get("hasFrame").asBoolean());
        assertEquals(frame, details.get("frameUrl").asString());

        // delete the frame, keep the shot
        assertEquals(204, api.send("DELETE", frame, null).statusCode());
        JsonNode shot = getJson("/api/shots/" + shotId);
        assertFalse(shot.get("hasFrame").asBoolean());
        assertTrue(shot.get("frameImage").isNull());
        assertTrue(shot.get("frameUrl").isNull());
        assertEquals(404, api.getBytes(frame).statusCode());
        assertEquals(404, api.send("DELETE", frame, null).statusCode());

        api.send("DELETE", "/api/movies/" + movieId, null);
    }
}
