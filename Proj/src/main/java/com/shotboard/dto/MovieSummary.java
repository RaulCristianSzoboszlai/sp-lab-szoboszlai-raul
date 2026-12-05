package com.shotboard.dto;

import java.util.List;
import java.util.Map;

/**
 * Production summary of a movie, served by {@code GET /api/movies/{id}/summary}.
 *
 * @param totalRuntimeSeconds       sum of all shot durations
 * @param totalRuntimeFormatted     the same as hh:mm:ss
 * @param averageShotDurationSeconds rounded to one decimal; 0 when there are no shots
 * @param scenes                    shots per scene, in story order
 * @param longestScene              scene with the largest duration (ties: lower number); null when there are no scenes
 * @param groupings                 groups of shots keyed by strategy name ("location", "cameraAngle", "timeOfDay"),
 *                                  each sorted by shot count (descending), then key
 * @param shotsByLocation           same as {@code groupings.location}
 * @param shotsByCameraAngle        same as {@code groupings.cameraAngle}
 */
public record MovieSummary(Long movieId,
                           String title,
                           int totalRuntimeSeconds,
                           String totalRuntimeFormatted,
                           int sceneCount,
                           int shotCount,
                           double averageShotDurationSeconds,
                           List<SceneSummary> scenes,
                           SceneSummary longestScene,
                           Map<String, List<GroupSummary>> groupings,
                           List<GroupSummary> shotsByLocation,
                           List<GroupSummary> shotsByCameraAngle) {
}
