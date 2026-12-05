package com.shotboard;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests of {@code GET /api/movies/{id}/summary} (Visitor + Strategy).
 */
@ActiveProfiles("test") // in-memory database, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SummaryEndpointIntegrationTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private Environment environment;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
    }

    private long post(String path, String body) throws Exception {
        HttpResponse<String> created = api.send("POST", path, body);
        assertEquals(201, created.statusCode(), created.body());
        return ApiClient.idFromLocation(created);
    }

    private void shot(long sceneId, String angle, int seconds, String location) throws Exception {
        String locationJson = location == null ? "null" : "\"" + location + "\"";
        post("/api/scenes/" + sceneId + "/shots", "{\"description\":\"A shot\",\"cameraAngle\":\"" + angle
                + "\",\"durationSeconds\":" + seconds + ",\"location\":" + locationJson + "}");
    }

    private JsonNode getSummary(long movieId) throws Exception {
        HttpResponse<String> response = api.send("GET", "/api/movies/" + movieId + "/summary", null);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    /**
     * The given property of every object in the array; the elements themselves when property is null.
     */
    private static List<String> values(JsonNode array, String property) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add((property == null ? node : node.get(property)).asString()));
        return values;
    }

    @Test
    void summaryOfTheLastTrain() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"The Last Train\"}");
        long station = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Train station\",\"timeOfDay\":\"NIGHT\"}");
        shot(station, "WIDE", 8, "Gara de Nord");
        shot(station, "CLOSE_UP", 4, "Gara de Nord");
        shot(station, "WIDE", 6, "gara de nord");
        long train = post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Inside the train\",\"timeOfDay\":\"DAY\"}");
        shot(train, "MEDIUM", 12, "Train wagon");
        shot(train, "OVER_THE_SHOULDER", 7, null);

        JsonNode summary = getSummary(movieId);

        assertEquals(movieId, summary.get("movieId").asLong());
        assertEquals("The Last Train", summary.get("title").asString());
        assertEquals(37, summary.get("totalRuntimeSeconds").asInt());
        assertEquals("00:00:37", summary.get("totalRuntimeFormatted").asString());
        assertEquals(2, summary.get("sceneCount").asInt());
        assertEquals(5, summary.get("shotCount").asInt());
        assertEquals(7.4, summary.get("averageShotDurationSeconds").asDouble());

        JsonNode scenes = summary.get("scenes");
        assertEquals(List.of("Train station", "Inside the train"), values(scenes, "title"));
        assertEquals(3, scenes.get(0).get("shotCount").asInt());
        assertEquals(18, scenes.get(0).get("durationSeconds").asInt());
        assertEquals(19, scenes.get(1).get("durationSeconds").asInt());
        assertEquals("Inside the train", summary.get("longestScene").get("title").asString());
        assertEquals(train, summary.get("longestScene").get("id").asLong());

        JsonNode byLocation = summary.get("shotsByLocation");
        assertEquals(List.of("Gara de Nord", "Train wagon", "Unspecified"), values(byLocation, "key"));
        assertEquals(3, byLocation.get(0).get("shotCount").asInt());
        assertEquals(18, byLocation.get(0).get("totalDurationSeconds").asInt());
        assertEquals(List.of("1.1", "1.2", "1.3"), values(byLocation.get(0).get("shots"), null));

        assertEquals(List.of("Wide", "Close-up", "Medium", "Over-the-shoulder"),
                values(summary.get("shotsByCameraAngle"), "key"));
        assertEquals(List.of("Night", "Day"), values(summary.get("groupings").get("timeOfDay"), "key"));
        assertEquals(summary.get("shotsByLocation"), summary.get("groupings").get("location"));
    }

    @Test
    void summaryOfAnEmptyMovie() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Untitled\"}");

        JsonNode summary = getSummary(movieId);

        assertEquals(0, summary.get("totalRuntimeSeconds").asInt());
        assertEquals("00:00:00", summary.get("totalRuntimeFormatted").asString());
        assertEquals(0, summary.get("sceneCount").asInt());
        assertEquals(0, summary.get("shotCount").asInt());
        assertTrue(summary.get("longestScene").isNull());
        assertEquals(0, summary.get("shotsByLocation").size());
    }

    @Test
    void summaryOfUnknownMovieReturns404() throws Exception {
        assertEquals(404, api.send("GET", "/api/movies/999999/summary", null).statusCode());
    }
}
