package com.shotboard.dto;

import java.util.List;

/**
 * One group of a grouping in the movie summary (e.g. all the shots filmed at "Gara de Nord").
 *
 * @param shots codes of the shots in the group, in story order (e.g. ["1.1", "1.3"])
 */
public record GroupSummary(String key, int shotCount, int totalDurationSeconds, List<String> shots) {
}
