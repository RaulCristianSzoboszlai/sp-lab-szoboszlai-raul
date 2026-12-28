package com.shotboard.remote;

import com.shotboard.ApiClient;
import com.shotboard.TestImages;
import com.shotboard.persistence.mongo.MongoConnectionInfo;
import com.shotboard.persistence.mongo.MovieDocument;
import com.shotboard.persistence.mongo.SceneDocument;
import com.shotboard.persistence.mongo.ShotDocument;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.mongodb.autoconfigure.MongoConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.Reader;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The application on the <b>real remote database</b> (MongoDB Atlas, a VM): the same connection string as the
 * application ({@code MONGODB_URI} or {@code shotboard-secrets.properties}), but the database
 * {@value #DATABASE}, so the real data in {@code shotboard} is never touched. The database is dropped at the end.
 * <p>
 * Not part of {@code ./mvnw test} (tag {@code remote}, excluded in {@code pom.xml}), because it needs the
 * network and the password. Run it with {@code ./mvnw test -Premote}; without a connection string it is skipped.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.mongodb.database=" + RemoteMongoConnectionTests.DATABASE, // instead of the one in the URI
        "shotboard.seed-demo=false"
})
@ActiveProfiles("test")
@Tag("remote")
@EnabledIf(value = "remoteDatabaseIsConfigured",
        disabledReason = "no MONGODB_URI (environment variable or shotboard-secrets.properties)")
@TestInstance(TestInstance.Lifecycle.PER_CLASS) // one setup and one clean-up for the remote database
class RemoteMongoConnectionTests {

    static final String DATABASE = "shotboard_test";
    private static final Path SECRETS_FILE = Path.of("shotboard-secrets.properties");

    private static final Logger log = LoggerFactory.getLogger(RemoteMongoConnectionTests.class);

    @Autowired
    private MongoConnectionDetails connectionDetails;

    @Autowired
    private MongoTemplate mongo;

    @Autowired
    private Environment environment;

    private ApiClient api;

    static boolean remoteDatabaseIsConfigured() {
        return configuredUri() != null;
    }

    /**
     * The connection string the application is configured with, read the way Spring reads it:
     * the {@code MONGODB_URI} environment variable first, then {@code shotboard-secrets.properties}.
     */
    private static String configuredUri() {
        String fromEnvironment = System.getenv("MONGODB_URI");
        if (fromEnvironment != null && !fromEnvironment.isBlank()) {
            return fromEnvironment.trim();
        }
        if (!Files.isRegularFile(SECRETS_FILE)) {
            return null;
        }
        Properties secrets = new Properties();
        try (Reader reader = Files.newBufferedReader(SECRETS_FILE)) {
            secrets.load(reader);
        } catch (IOException e) {
            return null;
        }
        String fromFile = secrets.getProperty("MONGODB_URI");
        return fromFile == null || fromFile.isBlank() ? null : fromFile.trim();
    }

    @BeforeAll
    void startFromAnEmptyTestDatabase() {
        assertEquals(DATABASE, mongo.getDb().getName(), "the remote test may only use " + DATABASE);
        mongo.getDb().drop(); // leftovers of an interrupted run
        api = new ApiClient(environment);
        log.info("Remote test on {}, database {}",
                MongoConnectionInfo.describe(connectionDetails.getConnectionString()), DATABASE);
    }

    @AfterAll
    void dropTheTestDatabase() {
        if (DATABASE.equals(mongo.getDb().getName())) { // never the real "shotboard"
            mongo.getDb().drop();
        }
    }

    @Test
    void theApplicationUsesTheConfiguredRemoteServer() {
        String uri = connectionDetails.getConnectionString().getConnectionString();
        assertEquals(MongoConnectionInfo.mask(configuredUri()), MongoConnectionInfo.mask(uri),
                "the application does not use MONGODB_URI");
        Document pong = mongo.executeCommand(new Document("ping", 1));
        assertEquals(1, ((Number) pong.get("ok")).intValue());
    }

    @Test
    void theHealthEndpointSeesTheRemoteDatabase() throws Exception {
        HttpResponse<String> health = api.send("GET", "/actuator/health", null);
        assertEquals(200, health.statusCode(), health.body());
        JsonNode body = JsonMapper.builder().build().readTree(health.body());
        assertEquals("UP", body.path("components").path("mongo").path("status").asString(), health.body());
    }

    @Test
    void aWholeStoryboardIsCreatedReadUpdatedAndDeletedOnTheRemoteDatabase() throws Exception {
        // create: movie -> scene -> shot, through the REST API
        HttpResponse<String> movie = api.send("POST", "/api/movies", "{\"title\":\"Remote check\"}");
        assertEquals(201, movie.statusCode(), movie.body());
        long movieId = ApiClient.idFromLocation(movie);
        HttpResponse<String> scene = api.send("POST", "/api/movies/" + movieId + "/scenes",
                "{\"title\":\"Platform\",\"location\":\"Gara de Nord\"}");
        assertEquals(201, scene.statusCode(), scene.body());
        long sceneId = ApiClient.idFromLocation(scene);
        HttpResponse<String> shot = api.send("POST", "/api/scenes/" + sceneId + "/shots",
                "{\"description\":\"Wide shot of empty platform\",\"cameraAngle\":\"WIDE\",\"durationSeconds\":8}");
        assertEquals(201, shot.statusCode(), shot.body());
        long shotId = ApiClient.idFromLocation(shot);

        // the documents are really in the remote collections
        assertEquals(1, mongo.count(Query.query(Criteria.where("_id").is(movieId)), MovieDocument.class));
        assertEquals(1, mongo.count(Query.query(Criteria.where("movieId").is(movieId)), SceneDocument.class));
        assertEquals(1, mongo.count(Query.query(Criteria.where("sceneId").is(sceneId)), ShotDocument.class));

        // the storyboard frame is stored in the remote database too (GridFS)
        byte[] png = TestImages.png();
        String framePath = "/api/shots/" + shotId + "/frame";
        HttpResponse<String> uploaded = api.upload(framePath, "file", "frame.png", "image/png", png);
        assertEquals(200, uploaded.statusCode(), uploaded.body());
        assertEquals(1, mongo.getCollection("fs.files").countDocuments());
        HttpResponse<byte[]> frame = api.getBytes(framePath);
        assertArrayEquals(png, frame.body());
        assertEquals(304, api.getBytes(framePath, "If-Modified-Since",
                frame.headers().firstValue("Last-Modified").orElseThrow()).statusCode());

        // read back the whole tree and the summary
        HttpResponse<String> tree = api.send("GET", "/api/movies/" + movieId + "/tree", null);
        assertEquals(200, tree.statusCode());
        assertTrue(tree.body().contains("Wide shot of empty platform"), tree.body());
        HttpResponse<String> summary = api.send("GET", "/api/movies/" + movieId + "/summary", null);
        assertEquals(8, ApiClient.jsonNumber(summary.body(), "totalRuntimeSeconds"), summary.body());

        // update
        HttpResponse<String> updated = api.send("PUT", "/api/shots/" + shotId,
                "{\"description\":\"Close-up of the ticket\",\"cameraAngle\":\"CLOSE_UP\",\"durationSeconds\":5}");
        assertEquals(200, updated.statusCode(), updated.body());
        assertTrue(api.send("GET", "/api/shots/" + shotId, null).body().contains("Close-up of the ticket"));

        // delete the movie: the scene, the shot and its frame go with it
        assertEquals(204, api.send("DELETE", "/api/movies/" + movieId, null).statusCode());
        assertEquals(404, api.send("GET", "/api/movies/" + movieId, null).statusCode());
        assertEquals(0, mongo.count(Query.query(Criteria.where("movieId").is(movieId)), SceneDocument.class));
        assertEquals(0, mongo.count(Query.query(Criteria.where("sceneId").is(sceneId)), ShotDocument.class));
        assertEquals(0, mongo.getCollection("fs.files").countDocuments());
        assertEquals(0, mongo.getCollection("fs.chunks").countDocuments());
    }
}
