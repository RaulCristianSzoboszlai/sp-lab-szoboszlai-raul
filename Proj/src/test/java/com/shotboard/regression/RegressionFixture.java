package com.shotboard.regression;

import com.shotboard.ApiClient;
import com.shotboard.TestImages;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Builds, <b>only through the REST API</b>, the storyboard used by the non-regression tests:
 * <ul>
 *     <li>"The Last Train": 3 scenes, 8 shots, 55 s; scene 2 is created before scene 1, the shots of scene 1
 *     out of order, scene 3 gets its number automatically; the movie, scene 3 and shot 3.2 are edited after
 *     being created; shot 1.2 has a PNG storyboard frame;</li>
 *     <li>"Untitled": an empty movie.</li>
 * </ul>
 * It knows nothing about the database or the disk, so it stays valid whatever the persistence layer is.
 * It remembers the ids it created (for {@link JsonNormalizer}) and the responses of the write requests.
 */
final class RegressionFixture {

    static final String LAST_TRAIN = "last-train";
    static final String EMPTY = "empty";

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(movie|scene|shot)(?::([\\w.-]+))?}");

    private final ApiClient api;
    private final JsonNormalizer normalizer = new JsonNormalizer();
    private final Map<String, Long> movies = new HashMap<>();
    private final Map<String, Long> scenes = new HashMap<>(); // scene number -> id
    private final Map<String, Long> shots = new HashMap<>();  // shot code ("1.2") -> id
    private final Map<String, Recorded> writes = new LinkedHashMap<>();

    /**
     * A request and its response, as stored in the golden files.
     */
    record Recorded(String method, String path, HttpResponse<String> response) {
    }

    private RegressionFixture(ApiClient api) {
        this.api = api;
    }

    /**
     * Deletes every movie (left by other test classes sharing the application), then builds the storyboard.
     */
    static RegressionFixture build(ApiClient api) throws Exception {
        RegressionFixture fixture = new RegressionFixture(api);
        fixture.deleteAllMovies();
        fixture.buildTheLastTrain();
        fixture.buildEmptyMovie();
        return fixture;
    }

    ApiClient api() {
        return api;
    }

    JsonNormalizer normalizer() {
        return normalizer;
    }

    Map<String, Recorded> writes() {
        return writes;
    }

    long movieId() {
        return movies.get(LAST_TRAIN);
    }

    long sceneId(int number) {
        return scenes.get(String.valueOf(number));
    }

    long shotId(String code) {
        return shots.get(code);
    }

    /**
     * Replaces the placeholders of a path or message with the real ids:
     * {@code {movie}}, {@code {movie:empty}}, {@code {scene:2}}, {@code {shot:1.2}}.
     */
    String resolve(String template) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(2);
            Long id = switch (matcher.group(1)) {
                case "movie" -> movies.get(key == null ? LAST_TRAIN : key);
                case "scene" -> scenes.get(key);
                default -> shots.get(key);
            };
            if (id == null) {
                throw new IllegalArgumentException("Unknown placeholder " + matcher.group() + " in " + template);
            }
            matcher.appendReplacement(result, String.valueOf(id));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private void deleteAllMovies() throws Exception {
        HttpResponse<String> all = api.send("GET", "/api/movies", null);
        assertEquals(200, all.statusCode(), all.body());
        for (JsonNode movie : JSON.readTree(all.body())) {
            HttpResponse<String> deleted = api.send("DELETE", "/api/movies/" + movie.get("id").asLong(), null);
            assertEquals(204, deleted.statusCode(), deleted.body());
        }
    }

    private void buildTheLastTrain() throws Exception {
        long movieId = create("create-movie", "/api/movies", """
                { "title": "Last Train (working title)", "genre": "Drama" }
                """);
        register("movie", LAST_TRAIN, movieId, movies);
        write("update-movie", "PUT", "/api/movies/" + movieId, """
                { "title": "The Last Train", "genre": "Drama", "director": "Ana Popescu",
                  "description": "A man runs to catch the last night train out of Bucharest and has to decide what he leaves behind." }
                """);

        // scene 2 first, then scene 1, then scene 3 numbered automatically (last + 1)
        String scenesPath = "/api/movies/" + movieId + "/scenes";
        scene(2, create("create-scene", scenesPath, """
                { "number": 2, "title": "Inside the train", "timeOfDay": "NIGHT",
                  "description": "He jumped on the last wagon after all; a quiet ride through the city lights." }
                """));
        scene(1, create(null, scenesPath, """
                { "number": 1, "title": "Train station", "timeOfDay": "NIGHT",
                  "description": "The main character arrives on an empty platform just as the last train departs." }
                """));
        scene(3, create("create-scene-next-number", scenesPath, """
                { "title": "Arrival", "timeOfDay": "NIGHT" }
                """));
        write("update-scene", "PUT", "/api/scenes/" + sceneId(3), """
                { "title": "Arrival at dawn", "timeOfDay": "DAY",
                  "description": "The train reaches the mountains in the morning." }
                """);

        // shots of scene 1 out of order; the client cannot set the frame image and the location is trimmed
        String scene1 = "/api/scenes/" + sceneId(1) + "/shots";
        shot("1.3", create("create-shot", scene1, """
                { "number": 3, "description": "Train leaving, seen from behind", "cameraAngle": "WIDE",
                  "durationSeconds": 6, "location": "Gara de Nord" }
                """));
        shot("1.1", create(null, scene1, """
                { "number": 1, "description": "Wide shot of empty platform", "cameraAngle": "WIDE",
                  "durationSeconds": 8, "location": "Gara de Nord" }
                """));
        shot("1.2", create("create-shot-trimmed-and-read-only", scene1, """
                { "number": 2, "description": "  Close-up on character's face  ", "cameraAngle": "CLOSE_UP",
                  "durationSeconds": 4, "location": " Gara de Nord ", "dialogue": "I'm too late...",
                  "frameImage": "../../evil.png", "code": "9.9", "sceneId": 123456 }
                """));

        // shots of scene 2 numbered automatically
        String scene2 = "/api/scenes/" + sceneId(2) + "/shots";
        shot("2.1", create("create-shot-next-number", scene2, """
                { "description": "Passenger looking out of the window", "cameraAngle": "MEDIUM",
                  "durationSeconds": 10, "location": "Train wagon" }
                """));
        shot("2.2", create(null, scene2, """
                { "description": "Ticket inspector asks for the ticket", "cameraAngle": "OVER_THE_SHOULDER",
                  "durationSeconds": 7, "location": "Train wagon", "dialogue": "Ticket, please." }
                """));
        shot("2.3", create(null, scene2, """
                { "description": "City lights passing by the window", "cameraAngle": "POINT_OF_VIEW",
                  "durationSeconds": 5, "location": "Train wagon" }
                """));

        // scene 3: shot 3.2 is edited after being created
        String scene3 = "/api/scenes/" + sceneId(3) + "/shots";
        shot("3.1", create(null, scene3, """
                { "description": "Train crossing a bridge over the valley", "cameraAngle": "AERIAL",
                  "durationSeconds": 9, "location": "Prahova Valley" }
                """));
        shot("3.2", create(null, scene3, """
                { "description": "Character gets off", "cameraAngle": "MEDIUM", "durationSeconds": 3 }
                """));
        write("update-shot", "PUT", "/api/shots/" + shotId("3.2"), """
                { "description": "Character steps off the train", "cameraAngle": "LOW_ANGLE",
                  "durationSeconds": 6, "location": "Sinaia station", "dialogue": "So this is where it ends." }
                """);

        // storyboard frame of shot 1.2
        String framePath = "/api/shots/" + shotId("1.2") + "/frame";
        HttpResponse<String> uploaded = api.upload(framePath, "file", "face.png", "image/png", TestImages.png());
        assertEquals(200, uploaded.statusCode(), uploaded.body());
        writes.put("upload-frame", new Recorded("POST", framePath, uploaded));
    }

    private void buildEmptyMovie() throws Exception {
        long id = create("create-movie-trimmed", "/api/movies", """
                { "title": "  Untitled  ", "genre": "   ", "director": "" }
                """);
        register("movie", EMPTY, id, movies);
    }

    /**
     * POSTs the body, expects 201 and returns the id from the {@code Location} header.
     *
     * @param name name under which the response is kept for the golden master; null = not kept
     */
    private long create(String name, String path, String body) throws Exception {
        HttpResponse<String> created = api.send("POST", path, body);
        assertEquals(201, created.statusCode(), created.body());
        if (name != null) {
            writes.put(name, new Recorded("POST", path, created));
        }
        return ApiClient.idFromLocation(created);
    }

    private void write(String name, String method, String path, String body) throws Exception {
        HttpResponse<String> response = api.send(method, path, body);
        assertEquals(200, response.statusCode(), response.body());
        writes.put(name, new Recorded(method, path, response));
    }

    private void scene(int number, long id) {
        register("scene", String.valueOf(number), id, scenes);
    }

    private void shot(String code, long id) {
        register("shot", code, id, shots);
    }

    private void register(String kind, String label, long id, Map<String, Long> ids) {
        ids.put(label, id);
        normalizer.register(kind, id, label);
    }
}
