package com.shotboard;

import com.shotboard.persistence.mongo.SceneDocument;
import com.shotboard.persistence.mongo.ShotDocument;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The application starts, serves the web interface and is connected to MongoDB.
 */
@ShotBoardIntegrationTest // throwaway MongoDB database, see MongoTestSupport
class ShotBoardApplicationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private MongoTemplate mongo;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> get(String path) throws Exception {
        String port = environment.getProperty("local.server.port");
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void contextLoads() {
    }

    @Test
    void indexPageIsServed() throws Exception {
        HttpResponse<String> index = get("/");
        assertEquals(200, index.statusCode());
        assertTrue(index.body().contains("ShotBoard"), index.body());
    }

    @Test
    void theApplicationTalksToItsOwnMongoDatabase() {
        Document pong = mongo.executeCommand(new Document("ping", 1));
        assertEquals(1, ((Number) pong.get("ok")).intValue());
        String database = mongo.getDb().getName();
        assertTrue(database.startsWith(MongoTestSupport.DATABASE_PREFIX), database);
    }

    @Test
    void theHealthEndpointReportsTheDatabase() throws Exception {
        HttpResponse<String> health = get("/actuator/health");
        assertEquals(200, health.statusCode(), health.body());
        JsonNode body = JsonMapper.builder().build().readTree(health.body());
        assertEquals("UP", body.path("status").asString(), health.body());
        assertEquals("UP", body.path("components").path("mongo").path("status").asString(), health.body());
    }

    @Test
    void onlyTheHealthEndpointIsExposed() throws Exception {
        assertEquals(404, get("/actuator/env").statusCode());
        assertEquals(404, get("/actuator/beans").statusCode());
    }

    @Test
    void theNumbersAreProtectedByUniqueIndexes() {
        assertUniqueIndex(SceneDocument.class, "movieId");
        assertUniqueIndex(ShotDocument.class, "sceneId");
    }

    private void assertUniqueIndex(Class<?> document, String parentField) {
        List<IndexInfo> indexes = mongo.indexOps(document).getIndexInfo();
        assertTrue(indexes.stream().anyMatch(index -> index.isUnique()
                        && index.getIndexFields().stream().map(field -> field.getKey()).toList()
                        .equals(List.of(parentField, "number"))),
                () -> document.getSimpleName() + " indexes: " + indexes);
    }
}
