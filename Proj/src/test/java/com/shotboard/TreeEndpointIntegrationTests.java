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
 * Integration tests of {@code GET /api/movies/{id}/tree} (Composite + Visitor).
 */
@ActiveProfiles("test") // in-memory database, see application-test.properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TreeEndpointIntegrationTests {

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

    private JsonNode getTree(long movieId) throws Exception {
        HttpResponse<String> response = api.send("GET", "/api/movies/" + movieId + "/tree", null);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private static List<String> labels(JsonNode nodes) {
        List<String> labels = new ArrayList<>();
        nodes.forEach(node -> labels.add(node.get("label").asString()));
        return labels;
    }

    @Test
    void treeOfTheLastTrainHasTheRightNestingOrderAndLabels() throws Exception {
        long movieId = post("/api/movies", """
                { "title": "The Last Train", "genre": "Drama", "director": "Szoboszlai Raul" }
                """);
        // scene 2 is created first: the tree must still list the scenes by number
        long scene2 = post("/api/movies/" + movieId + "/scenes",
                "{\"number\":2,\"title\":\"Inside the train\",\"timeOfDay\":\"NIGHT\"}");
        long scene1 = post("/api/movies/" + movieId + "/scenes",
                "{\"number\":1,\"title\":\"Train station\",\"timeOfDay\":\"NIGHT\"}");
        // shots of scene 1 created out of order as well
        post("/api/scenes/" + scene1 + "/shots", """
                { "number": 3, "description": "Train leaving, seen from behind", "cameraAngle": "WIDE",
                  "durationSeconds": 6, "location": "Gara de Nord" }
                """);
        long shot11 = post("/api/scenes/" + scene1 + "/shots", """
                { "number": 1, "description": "Wide shot of empty platform", "cameraAngle": "WIDE",
                  "durationSeconds": 8, "location": "Gara de Nord" }
                """);
        long shot12 = post("/api/scenes/" + scene1 + "/shots", """
                { "number": 2, "description": "Close-up on character's face", "cameraAngle": "CLOSE_UP",
                  "durationSeconds": 4, "location": "Gara de Nord", "dialogue": "I'm too late..." }
                """);
        post("/api/scenes/" + scene2 + "/shots", """
                { "description": "Empty seats in the wagon", "cameraAngle": "MEDIUM", "durationSeconds": 5 }
                """);
        assertEquals(200, api.upload("/api/shots/" + shot12 + "/frame", "file", "face.png", "image/png",
                TestImages.png()).statusCode());

        JsonNode tree = getTree(movieId);

        // movie (root)
        assertEquals("movie", tree.get("type").asString());
        assertEquals(movieId, tree.get("id").asLong());
        assertEquals("The Last Train", tree.get("label").asString());
        assertEquals("Szoboszlai Raul", tree.get("details").get("director").asString());
        assertEquals(2, tree.get("details").get("sceneCount").asInt());

        // scenes, ordered by number
        JsonNode scenes = tree.get("children");
        assertEquals(List.of("Scene 1: Train station (Night)", "Scene 2: Inside the train (Night)"), labels(scenes));
        assertEquals("scene", scenes.get(0).get("type").asString());
        assertEquals(scene1, scenes.get(0).get("id").asLong());
        assertEquals(3, scenes.get(0).get("details").get("shotCount").asInt());
        assertEquals("NIGHT", scenes.get(0).get("details").get("timeOfDay").asString());

        // shots, ordered by number inside their scene
        JsonNode shots = scenes.get(0).get("children");
        assertEquals(List.of("Shot 1.1: Wide shot of empty platform", "Shot 1.2: Close-up on character's face",
                "Shot 1.3: Train leaving, seen from behind"), labels(shots));
        assertEquals(List.of("Shot 2.1: Empty seats in the wagon"), labels(scenes.get(1).get("children")));

        JsonNode wide = shots.get(0);
        assertEquals("shot", wide.get("type").asString());
        assertEquals(shot11, wide.get("id").asLong());
        assertEquals(0, wide.get("children").size()); // leaf
        assertFalse(wide.get("details").get("hasFrame").asBoolean());
        assertTrue(wide.get("details").get("frameUrl").isNull());

        JsonNode closeUp = shots.get(1).get("details");
        assertEquals("1.2", closeUp.get("code").asString());
        assertEquals("CLOSE_UP", closeUp.get("cameraAngle").asString());
        assertEquals("Close-up", closeUp.get("cameraAngleLabel").asString());
        assertEquals(4, closeUp.get("durationSeconds").asInt());
        assertEquals("Gara de Nord", closeUp.get("location").asString());
        assertEquals("I'm too late...", closeUp.get("dialogue").asString());
        assertTrue(closeUp.get("hasFrame").asBoolean());
        assertEquals("/api/shots/" + shot12 + "/frame", closeUp.get("frameUrl").asString());
    }

    @Test
    void treeOfAnEmptyMovieHasNoChildren() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Untitled\"}");

        JsonNode tree = getTree(movieId);

        assertEquals("Untitled", tree.get("label").asString());
        assertEquals(0, tree.get("children").size());
    }

    @Test
    void treeOfUnknownMovieReturns404() throws Exception {
        assertEquals(404, api.send("GET", "/api/movies/999999/tree", null).statusCode());
    }

    @Test
    void flatEndpointsStillDoNotExposeTreeProperties() throws Exception {
        long movieId = post("/api/movies", "{\"title\":\"Flat\"}");
        post("/api/movies/" + movieId + "/scenes", "{\"title\":\"Only scene\"}");

        HttpResponse<String> movie = api.send("GET", "/api/movies/" + movieId, null);
        assertFalse(movie.body().contains("\"children\""), movie.body());
        assertFalse(movie.body().contains("\"label\""), movie.body());
        HttpResponse<String> scenes = api.send("GET", "/api/movies/" + movieId + "/scenes", null);
        assertFalse(scenes.body().contains("\"children\""), scenes.body());
    }
}
