package com.shotboard.validation;

import com.shotboard.ApiClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base of the validation (acceptance) tests: the steps of a user, made only through HTTP. The tests know the
 * requirements (see {@code docs/VALIDATION_PLAN.md}) and the REST API, not the classes behind it.
 * <p>
 * The database is shared with the other test classes, so every test creates its own movie and never assumes that
 * the list of movies contains nothing else.
 */
abstract class ValidationTestSupport {

    protected static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    protected Environment environment;

    protected ApiClient api;

    @BeforeEach
    void connect() {
        api = new ApiClient(environment);
    }

    /** A JSON object as name, value, name, value, ... */
    protected static Map<String, Object> fields(Object... namesAndValues) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            fields.put((String) namesAndValues[i], namesAndValues[i + 1]);
        }
        return fields;
    }

    // ------------------------------------------------------------------ steps

    protected long createMovie(String title) throws Exception {
        return id(create("/api/movies", fields("title", title)));
    }

    protected long createScene(long movieId, String title) throws Exception {
        return id(create("/api/movies/" + movieId + "/scenes", fields("title", title)));
    }

    protected long createShot(long sceneId, String description, int seconds) throws Exception {
        return createShot(sceneId, description, seconds, null, null);
    }

    protected long createShot(long sceneId, String description, int seconds, String cameraAngle, String location)
            throws Exception {
        return id(create("/api/scenes/" + sceneId + "/shots", fields("description", description,
                "durationSeconds", seconds, "cameraAngle", cameraAngle, "location", location)));
    }

    /** POST that must succeed; returns the created element. */
    protected JsonNode create(String path, Map<String, Object> body) throws Exception {
        return json(201, api.send("POST", path, JSON.writeValueAsString(body)));
    }

    /** PUT that must succeed; returns the saved element. */
    protected JsonNode update(String path, Map<String, Object> body) throws Exception {
        return json(200, api.send("PUT", path, JSON.writeValueAsString(body)));
    }

    /** GET that must succeed. */
    protected JsonNode view(String path) throws Exception {
        return json(200, api.send("GET", path, null));
    }

    protected void delete(String path) throws Exception {
        HttpResponse<String> response = api.send("DELETE", path, null);
        assertEquals(204, response.statusCode(), response.body());
    }

    protected HttpResponse<String> uploadFrame(long shotId, String filename, String type, byte[] image)
            throws Exception {
        return api.upload(framePath(shotId), "file", filename, type, image);
    }

    protected static String framePath(long shotId) {
        return "/api/shots/" + shotId + "/frame";
    }

    // ------------------------------------------------------------------ checks

    protected static JsonNode json(int expectedStatus, HttpResponse<String> response) {
        assertEquals(expectedStatus, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    protected void assertDoesNotExist(String path) throws Exception {
        assertEquals(404, api.getBytes(path).statusCode(), path);
    }

    protected static void assertError(int status, String message, HttpResponse<String> response) {
        assertEquals(message, json(status, response).path("error").asString());
    }

    protected static long id(JsonNode element) {
        return element.get("id").asLong();
    }

    /** The given property of every element of an array, as text. */
    protected static List<String> values(JsonNode array, String property) {
        List<String> values = new ArrayList<>();
        array.forEach(element -> values.add(element.get(property).asString()));
        return values;
    }
}
