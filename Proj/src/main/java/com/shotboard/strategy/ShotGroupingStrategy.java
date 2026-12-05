package com.shotboard.strategy;

import com.shotboard.models.Shot;

/**
 * Strategy pattern - Strategy participant: one way of grouping the shots of a movie in the summary
 * (by location, by camera angle, ...). The context ({@code SummaryVisitor}) feeds every shot to every
 * strategy and does not know which criteria exist: adding a new grouping means adding one new
 * {@code @Component} implementing this interface.
 */
public interface ShotGroupingStrategy {

    /**
     * Key used when a shot has no value for the criterion.
     */
    String UNSPECIFIED = "Unspecified";

    /**
     * Name of the grouping in the summary JSON, e.g. "location".
     */
    String name();

    /**
     * Display key of the group the shot belongs to; never null ({@link #UNSPECIFIED} when unknown).
     * Keys are compared case-insensitively by the summary.
     */
    String groupKey(Shot shot);

    /**
     * Trimmed value, or {@link #UNSPECIFIED} when null / blank.
     */
    static String keyOrUnspecified(String value) {
        if (value == null || value.isBlank()) {
            return UNSPECIFIED;
        }
        return value.trim();
    }
}
