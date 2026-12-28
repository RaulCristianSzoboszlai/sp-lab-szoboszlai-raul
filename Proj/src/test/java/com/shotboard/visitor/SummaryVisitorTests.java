package com.shotboard.visitor;

import com.shotboard.dto.GroupSummary;
import com.shotboard.dto.MovieSummary;
import com.shotboard.models.*;
import com.shotboard.strategy.GroupByCameraAngleStrategy;
import com.shotboard.strategy.GroupByLocationStrategy;
import com.shotboard.strategy.GroupByTimeOfDayStrategy;
import com.shotboard.strategy.ShotGroupingStrategy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests of the summary computed by the {@link SummaryVisitor}, on entities built in memory (no database).
 */
@Tag("unit")
class SummaryVisitorTests {

    private static final List<ShotGroupingStrategy> STRATEGIES = List.of(
            new GroupByLocationStrategy(), new GroupByCameraAngleStrategy(), new GroupByTimeOfDayStrategy());

    private static Scene scene(Movie movie, int number, String title, TimeOfDay timeOfDay) {
        Scene scene = new Scene(number, title);
        scene.setTimeOfDay(timeOfDay);
        movie.addScene(scene);
        return scene;
    }

    private static void shot(Scene scene, int number, CameraAngle angle, int seconds, String location) {
        scene.addShot(new Shot(number, "Shot " + number, angle, seconds, location));
    }

    private static MovieSummary summarize(Movie movie, List<ShotGroupingStrategy> strategies) {
        SummaryVisitor visitor = new SummaryVisitor(strategies);
        movie.accept(visitor);
        return visitor.getSummary();
    }

    private static List<String> keys(List<GroupSummary> groups) {
        return groups.stream().map(GroupSummary::key).toList();
    }

    @Test
    void summaryOfTheExampleMovie() {
        Movie movie = new Movie("The Last Train");
        Scene station = scene(movie, 1, "Train station", TimeOfDay.NIGHT);
        shot(station, 1, CameraAngle.WIDE, 8, "Gara de Nord");
        shot(station, 2, CameraAngle.CLOSE_UP, 4, "Gara de Nord");
        shot(station, 3, CameraAngle.WIDE, 6, " gara de nord "); // same location, other spelling
        Scene train = scene(movie, 2, "Inside the train", TimeOfDay.DAY);
        shot(train, 1, CameraAngle.MEDIUM, 12, "Train wagon");
        shot(train, 2, CameraAngle.OVER_THE_SHOULDER, 7, null);

        MovieSummary summary = summarize(movie, STRATEGIES);

        assertEquals("The Last Train", summary.title());
        assertEquals(37, summary.totalRuntimeSeconds());
        assertEquals("00:00:37", summary.totalRuntimeFormatted());
        assertEquals(2, summary.sceneCount());
        assertEquals(5, summary.shotCount());
        assertEquals(7.4, summary.averageShotDurationSeconds());

        assertEquals(3, summary.scenes().get(0).shotCount());
        assertEquals(18, summary.scenes().get(0).durationSeconds());
        assertEquals(2, summary.scenes().get(1).shotCount());
        assertEquals(19, summary.scenes().get(1).durationSeconds());
        // longest by duration, not by number of shots
        assertEquals(2, summary.longestScene().number());

        // location: case-insensitive, first spelling kept; sorted by count desc, then key
        GroupSummary garaDeNord = summary.shotsByLocation().get(0);
        assertEquals("Gara de Nord", garaDeNord.key());
        assertEquals(3, garaDeNord.shotCount());
        assertEquals(18, garaDeNord.totalDurationSeconds());
        assertEquals(List.of("1.1", "1.2", "1.3"), garaDeNord.shots());
        assertEquals(List.of("Gara de Nord", "Train wagon", "Unspecified"), keys(summary.shotsByLocation()));

        assertEquals(List.of("Wide", "Close-up", "Medium", "Over-the-shoulder"), keys(summary.shotsByCameraAngle()));
        assertEquals(List.of("1.1", "1.3"), summary.shotsByCameraAngle().get(0).shots());

        assertEquals(List.of("Night", "Day"), keys(summary.groupings().get("timeOfDay")));
        assertEquals(List.of("location", "cameraAngle", "timeOfDay"), List.copyOf(summary.groupings().keySet()));
        assertSame(summary.groupings().get("location"), summary.shotsByLocation());
    }

    @Test
    void emptyMovieHasZerosAndNoLongestScene() {
        MovieSummary summary = summarize(new Movie("Empty"), STRATEGIES);

        assertEquals(0, summary.totalRuntimeSeconds());
        assertEquals("00:00:00", summary.totalRuntimeFormatted());
        assertEquals(0, summary.sceneCount());
        assertEquals(0, summary.shotCount());
        assertEquals(0.0, summary.averageShotDurationSeconds());
        assertNull(summary.longestScene());
        assertTrue(summary.scenes().isEmpty());
        assertTrue(summary.shotsByLocation().isEmpty());
    }

    @Test
    void longestSceneTieGoesToTheLowerNumber() {
        Movie movie = new Movie("Tie");
        Scene second = scene(movie, 2, "Second", null);
        shot(second, 1, CameraAngle.WIDE, 10, null);
        Scene first = scene(movie, 1, "First", null);
        shot(first, 1, CameraAngle.WIDE, 10, null);

        assertEquals(1, summarize(movie, STRATEGIES).longestScene().number());
    }

    @Test
    void newGroupingNeedsOnlyANewStrategy() {
        ShotGroupingStrategy byDialogue = new ShotGroupingStrategy() {
            @Override
            public String name() {
                return "dialogue";
            }

            @Override
            public String groupKey(Shot shot) {
                return shot.getDialogue() == null ? "Silent" : "Spoken";
            }
        };
        Movie movie = new Movie("Silent film");
        shot(scene(movie, 1, "Only scene", null), 1, CameraAngle.WIDE, 3, null);

        MovieSummary summary = summarize(movie, List.of(byDialogue));

        assertEquals(List.of("Silent"), keys(summary.groupings().get("dialogue")));
        assertTrue(summary.shotsByLocation().isEmpty()); // location strategy not supplied
    }

    @Test
    void durationIsFormattedAsHoursMinutesSeconds() {
        assertEquals("01:02:05", SummaryVisitor.formatDuration(3725));
        assertEquals("00:01:00", SummaryVisitor.formatDuration(60));
    }
}
