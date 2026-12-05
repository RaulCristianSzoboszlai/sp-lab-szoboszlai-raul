package com.shotboard.visitor;

import com.shotboard.dto.GroupSummary;
import com.shotboard.dto.MovieSummary;
import com.shotboard.dto.SceneSummary;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.strategy.ShotGroupingStrategy;

import java.util.*;

/**
 * Visitor pattern - ConcreteVisitor participant: accumulates the production statistics of a movie
 * while traversing the Movie -> Scene -> Shot composite (runtime, shots per scene, longest scene).
 * <p>
 * Strategy pattern - Context participant: every visited shot is passed to every
 * {@link ShotGroupingStrategy}, which decides the group of the shot; the visitor only counts.
 * <p>
 * Relies on the pre-order traversal (a scene is visited right before its shots).
 * A new instance must be used for every movie.
 */
public class SummaryVisitor implements StoryVisitor {

    private static final String LOCATION = "location";
    private static final String CAMERA_ANGLE = "cameraAngle";

    private final List<ShotGroupingStrategy> strategies;
    // per strategy name: groups keyed by the lower-case key (case-insensitive grouping, first spelling kept)
    private final Map<String, Map<String, Group>> groups = new LinkedHashMap<>();
    private final List<SceneStats> scenes = new ArrayList<>();

    private Long movieId;
    private String title;
    private SceneStats currentScene;
    private int totalRuntimeSeconds;
    private int shotCount;

    public SummaryVisitor(List<ShotGroupingStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
        for (ShotGroupingStrategy strategy : this.strategies) {
            groups.put(strategy.name(), new LinkedHashMap<>());
        }
    }

    @Override
    public void visit(Movie movie) {
        movieId = movie.getId();
        title = movie.getTitle();
    }

    @Override
    public void visit(Scene scene) {
        currentScene = new SceneStats(scene.getId(), scene.getNumber(), scene.getTitle());
        scenes.add(currentScene);
    }

    @Override
    public void visit(Shot shot) {
        if (currentScene == null) {
            throw new IllegalStateException("Shot " + shot.getId() + " visited before its scene");
        }
        int duration = shot.getDurationSeconds() == null ? 0 : shot.getDurationSeconds();
        totalRuntimeSeconds += duration;
        shotCount++;
        currentScene.shotCount++;
        currentScene.durationSeconds += duration;

        for (ShotGroupingStrategy strategy : strategies) {
            String key = strategy.groupKey(shot);
            groups.get(strategy.name())
                    .computeIfAbsent(key.toLowerCase(Locale.ROOT), k -> new Group(key))
                    .add(shot.getCode(), duration);
        }
    }

    public MovieSummary getSummary() {
        List<SceneSummary> sceneSummaries = scenes.stream().map(SceneStats::toSummary).toList();
        SceneSummary longestScene = sceneSummaries.stream()
                .max(Comparator.comparingInt(SceneSummary::durationSeconds)
                        .thenComparing(SceneSummary::number, Comparator.reverseOrder()))
                .orElse(null);
        double average = shotCount == 0 ? 0 : Math.round(totalRuntimeSeconds * 10.0 / shotCount) / 10.0;

        Map<String, List<GroupSummary>> groupings = new LinkedHashMap<>();
        groups.forEach((name, byKey) -> groupings.put(name, byKey.values().stream()
                .map(Group::toSummary)
                .sorted(Comparator.comparingInt(GroupSummary::shotCount).reversed()
                        .thenComparing(GroupSummary::key, String.CASE_INSENSITIVE_ORDER))
                .toList()));

        return new MovieSummary(movieId, title, totalRuntimeSeconds, formatDuration(totalRuntimeSeconds),
                scenes.size(), shotCount, average, sceneSummaries, longestScene, groupings,
                groupings.getOrDefault(LOCATION, List.of()), groupings.getOrDefault(CAMERA_ANGLE, List.of()));
    }

    /**
     * Seconds as hh:mm:ss, e.g. 3725 -> "01:02:05".
     */
    public static String formatDuration(int seconds) {
        return String.format("%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60);
    }

    private static final class SceneStats {
        private final Long id;
        private final int number;
        private final String title;
        private int shotCount;
        private int durationSeconds;

        private SceneStats(Long id, Integer number, String title) {
            this.id = id;
            this.number = number == null ? 0 : number;
            this.title = title;
        }

        private SceneSummary toSummary() {
            return new SceneSummary(id, number, title, shotCount, durationSeconds);
        }
    }

    private static final class Group {
        private final String key;
        private final List<String> shots = new ArrayList<>();
        private int durationSeconds;

        private Group(String key) {
            this.key = key;
        }

        private void add(String shotCode, int duration) {
            shots.add(shotCode);
            durationSeconds += duration;
        }

        private GroupSummary toSummary() {
            return new GroupSummary(key, shots.size(), durationSeconds, List.copyOf(shots));
        }
    }
}
