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

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The demo movie is created on startup when {@code shotboard.seed-demo=true}, and only once.
 * Uses its own in-memory database, so the other test classes keep starting from an empty one.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "shotboard.seed-demo=true",
        "spring.datasource.url=jdbc:h2:mem:shotboardseedtest;DB_CLOSE_DELAY=-1"
})
class DemoDataSeederIntegrationTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private Environment environment;

    @Autowired
    private DemoDataSeeder seeder;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(environment);
    }

    private JsonNode get(String path) throws Exception {
        HttpResponse<String> response = api.send("GET", path, null);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    @Test
    void theExampleMovieIsCreatedOnStartup() throws Exception {
        JsonNode movies = get("/api/movies");
        assertEquals(1, movies.size());
        assertEquals("The Last Train", movies.get(0).get("title").asString());
        assertEquals(3, movies.get(0).get("sceneCount").asInt());

        JsonNode summary = get("/api/movies/" + movies.get(0).get("id").asLong() + "/summary");
        assertEquals(8, summary.get("shotCount").asInt());
        assertEquals(55, summary.get("totalRuntimeSeconds").asInt());
        assertEquals(2, summary.get("longestScene").get("number").asInt());
        assertEquals("Gara de Nord", summary.get("shotsByLocation").get(0).get("key").asString());

        JsonNode tree = get("/api/movies/" + movies.get(0).get("id").asLong() + "/tree");
        assertEquals("Shot 1.2: Close-up on character's face",
                tree.get("children").get(0).get("children").get(1).get("label").asString());
    }

    @Test
    void runningTheSeederAgainDoesNotDuplicateTheMovie() throws Exception {
        seeder.run();
        assertEquals(1, get("/api/movies").size());
    }
}
