package com.shotboard.validation;

import com.shotboard.ShotBoardIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validation of the {@code <summary>} functionality: REQ-10 ... REQ-14 of {@code docs/VALIDATION_PLAN.md}.
 * The expected numbers are computed by hand from the storyboard in {@link #aStoryboard()}.
 */
@ShotBoardIntegrationTest
@Tag("validation")
@DisplayName("Validation: summary")
class SummaryFeatureValidationTests extends ValidationTestSupport {

    private long movieId;

    /**
     * Given a movie with 2 scenes and 5 shots:
     * <pre>
     * 1 Train station     1.1 Wide     50 s Gara de Nord
     *                     1.2 Close-up  5 s Gara de Nord
     *                     1.3 Wide      6 s Platform 3
     * 2 Inside the train  2.1 Medium   40 s Train wagon
     *                     2.2 Close-up 30 s Gara de Nord
     * </pre>
     */
    @BeforeEach
    void aStoryboard() throws Exception {
        movieId = createMovie("Summarized");
        long station = createScene(movieId, "Train station");
        createShot(station, "Empty platform", 50, "WIDE", "Gara de Nord");
        createShot(station, "Face", 5, "CLOSE_UP", "Gara de Nord");
        createShot(station, "Train leaving", 6, "WIDE", "Platform 3");
        long train = createScene(movieId, "Inside the train");
        createShot(train, "Passenger", 40, "MEDIUM", "Train wagon");
        createShot(train, "The station from the window", 30, "CLOSE_UP", "Gara de Nord");
    }

    private JsonNode summary() throws Exception {
        return view("/api/movies/" + movieId + "/summary");
    }

    @Test
    @DisplayName("REQ-10: the summary shows the total estimated runtime (the sum of the shot durations)")
    void totalRuntime() throws Exception {
        // When the user opens the summary, then the runtime is 50 + 5 + 6 + 40 + 30 = 131 s
        assertEquals(131, summary().get("totalRuntimeSeconds").asInt());
        assertEquals("00:02:11", summary().get("totalRuntimeFormatted").asString());

        // When a shot of 9 s is added, then the runtime grows with it
        createShot(createScene(movieId, "Arrival"), "Mountains", 9);
        assertEquals(140, summary().get("totalRuntimeSeconds").asInt());
    }

    @Test
    @DisplayName("REQ-11: the summary shows the number of scenes and shots, also for a movie without any")
    void numberOfScenesAndShots() throws Exception {
        JsonNode summary = summary();
        assertEquals(2, summary.get("sceneCount").asInt());
        assertEquals(5, summary.get("shotCount").asInt());

        JsonNode empty = view("/api/movies/" + createMovie("Empty") + "/summary");
        assertEquals(0, empty.get("sceneCount").asInt());
        assertEquals(0, empty.get("shotCount").asInt());
        assertEquals(0, empty.get("totalRuntimeSeconds").asInt());
        assertTrue(empty.get("longestScene").isNull());
    }

    @Test
    @DisplayName("REQ-12: the summary shows the shots per scene and the longest scene (by duration)")
    void shotsPerSceneAndLongestScene() throws Exception {
        JsonNode summary = summary();

        JsonNode scenes = summary.get("scenes");
        assertEquals(List.of("Train station", "Inside the train"), values(scenes, "title"));
        assertEquals(List.of("3", "2"), values(scenes, "shotCount"));
        assertEquals(List.of("61", "70"), values(scenes, "durationSeconds"));

        // the longest scene is the one that lasts longer, not the one with more shots
        assertEquals("Inside the train", summary.get("longestScene").get("title").asString());
    }

    @Test
    @DisplayName("REQ-13: the summary groups the shots by location, also across scenes")
    void shotsGroupedByLocation() throws Exception {
        JsonNode locations = summary().get("groupings").get("location");

        assertEquals(3, locations.size());
        assertGroup(locations, "Gara de Nord", 85, List.of("1.1", "1.2", "2.2"));
        assertGroup(locations, "Platform 3", 6, List.of("1.3"));
        assertGroup(locations, "Train wagon", 40, List.of("2.1"));
    }

    @Test
    @DisplayName("REQ-14: the summary groups the shots by camera angle")
    void shotsGroupedByCameraAngle() throws Exception {
        JsonNode angles = summary().get("groupings").get("cameraAngle");

        assertEquals(3, angles.size());
        assertGroup(angles, "Wide", 56, List.of("1.1", "1.3"));
        assertGroup(angles, "Close-up", 35, List.of("1.2", "2.2"));
        assertGroup(angles, "Medium", 40, List.of("2.1"));
    }

    private static void assertGroup(JsonNode groups, String key, int seconds, List<String> shotCodes) {
        int index = values(groups, "key").indexOf(key);
        assertTrue(index >= 0, "No group '" + key + "' in " + groups);
        JsonNode group = groups.get(index);
        assertEquals(shotCodes.size(), group.get("shotCount").asInt(), key);
        assertEquals(seconds, group.get("totalDurationSeconds").asInt(), key);
        assertEquals(JSON.valueToTree(shotCodes), group.get("shots"), key);
    }
}
