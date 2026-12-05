package com.shotboard.dto;

/**
 * Statistics of one scene in the movie summary.
 */
public record SceneSummary(Long id, int number, String title, int shotCount, int durationSeconds) {
}
