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
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Golden master (non-regression) tests: every response of the REST API about the fixture storyboard
 * ({@link RegressionFixture}) must be identical to the one recorded in {@code src/test/resources/regression/golden}.
 * <p>
 * The golden files were recorded on the original version of the application (H2 + JPA). The real ids are
 * replaced with labels ({@link JsonNormalizer}), so the files stay valid on any database. Two JSON documents are
 * equal when they have the same properties and values; the order of the elements of an array matters,
 * the order of the properties of an object does not.
 * <p>
 * To record the files again (only when a change of the API is intended):
 * {@code ./mvnw verify "-Dit.groups=regression" "-Dregression.record=true"}, then review the diff before committing.
 */
@ShotBoardIntegrationTest
@Tag("regression")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GoldenMasterRegressionTests {

    private static final Path GOLDEN_DIR = Path.of("src", "test", "resources", "regression", "golden");
    private static final boolean RECORD = Boolean.getBoolean("regression.record");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private Environment environment;

    private RegressionFixture fixture;

    @BeforeAll
    void buildFixture() throws Exception {
        fixture = RegressionFixture.build(new ApiClient(environment));
    }

    /**
     * Every read endpoint, on the fixture.
     */
    static Stream<Arguments> readEndpoints() {
        return Stream.of(
                Arguments.of("movies", "/api/movies"),
                Arguments.of("movie", "/api/movies/{movie}"),
                Arguments.of("movie-tree", "/api/movies/{movie}/tree"),
                Arguments.of("movie-summary", "/api/movies/{movie}/summary"),
                Arguments.of("scenes-of-movie", "/api/movies/{movie}/scenes"),
                Arguments.of("scene-1", "/api/scenes/{scene:1}"),
                Arguments.of("scene-3", "/api/scenes/{scene:3}"),
                Arguments.of("shots-of-scene-1", "/api/scenes/{scene:1}/shots"),
                Arguments.of("shots-of-scene-2", "/api/scenes/{scene:2}/shots"),
                Arguments.of("shots-of-scene-3", "/api/scenes/{scene:3}/shots"),
                Arguments.of("shot-1.2", "/api/shots/{shot:1.2}"),
                Arguments.of("shot-3.2", "/api/shots/{shot:3.2}"),
                Arguments.of("empty-movie", "/api/movies/{movie:empty}"),
                Arguments.of("empty-movie-tree", "/api/movies/{movie:empty}/tree"),
                Arguments.of("empty-movie-summary", "/api/movies/{movie:empty}/summary"),
                Arguments.of("scenes-of-empty-movie", "/api/movies/{movie:empty}/scenes"));
    }

    /**
     * The write requests made while building the fixture (see {@link RegressionFixture}), in the order they are made.
     */
    static Stream<String> writeRequests() {
        return Stream.of("create-movie", "update-movie",
                "create-scene", "create-scene-next-number", "update-scene",
                "create-shot", "create-shot-trimmed-and-read-only", "create-shot-next-number", "update-shot",
                "upload-frame", "create-movie-trimmed");
    }

    @ParameterizedTest(name = "GET {1} matches golden/{0}.json")
    @MethodSource("readEndpoints")
    void readResponsesMatchTheGoldenMaster(String name, String pathTemplate) throws Exception {
        String path = fixture.resolve(pathTemplate);
        HttpResponse<String> response = fixture.api().send("GET", path, null);
        assertMatchesGolden(name, "GET", path, response);
    }

    @ParameterizedTest(name = "{0} matches golden/{0}.json")
    @MethodSource("writeRequests")
    void writeResponsesMatchTheGoldenMaster(String name) throws Exception {
        RegressionFixture.Recorded write = fixture.writes().get(name);
        assertMatchesGolden(name, write.method(), write.path(), write.response());
    }

    @Test
    void everyRecordedWriteIsChecked() {
        assertEquals(writeRequests().toList(), fixture.writes().keySet().stream().toList());
    }

    @Test
    void storyboardFrameIsServedUnchanged() throws Exception {
        HttpResponse<byte[]> frame = fixture.api().getBytes("/api/shots/" + fixture.shotId("1.2") + "/frame");
        assertEquals(200, frame.statusCode());
        assertEquals("image/png", frame.headers().firstValue("Content-Type").orElseThrow());
        assertArrayEquals(TestImages.png(), frame.body());
    }

    /**
     * Compares {status, location, body} of the response, with normalized ids, with {@code golden/<name>.json};
     * in record mode writes the file instead.
     */
    private void assertMatchesGolden(String name, String method, String path, HttpResponse<String> response)
            throws IOException {
        JsonNormalizer normalizer = fixture.normalizer();
        ObjectNode actual = JSON.createObjectNode();
        actual.put("request", method + " " + normalizer.normalizePath(path));
        actual.put("status", response.statusCode());
        response.headers().firstValue("Location")
                .ifPresent(location -> actual.put("location", normalizer.normalizePath(location)));
        actual.put("contentType", response.headers().firstValue("Content-Type").orElse(null));
        actual.set("body", normalizer.normalize(JSON.readTree(response.body())));

        Path file = GOLDEN_DIR.resolve(name + ".json");
        if (RECORD) {
            Files.createDirectories(GOLDEN_DIR);
            Files.writeString(file, pretty(actual) + "\n", StandardCharsets.UTF_8);
            return;
        }
        if (!Files.exists(file)) {
            fail("Missing golden file " + file + "; record it with -Dregression.record=true");
        }
        JsonNode expected = JSON.readTree(Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(expected, actual, () -> "The response of " + method + " " + path
                + " is different from " + file + "\nexpected:\n" + pretty(expected) + "\nactual:\n" + pretty(actual));
    }

    private static String pretty(JsonNode node) {
        return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(node).replace("\r\n", "\n");
    }
}
