package com.shotboard.observer;

/**
 * A change of the storyboard, pushed to the observers (and, as JSON, to the browsers listening on
 * {@code GET /api/events}).
 *
 * @param movieId    movie the changed element belongs to (the UI refreshes only if it shows that movie)
 * @param entityType {@link #MOVIE}, {@link #SCENE}, {@link #SHOT} or {@link #FRAME} (the storyboard frame of a shot)
 * @param action     {@link #CREATED}, {@link #UPDATED} or {@link #DELETED}
 * @param entityId   id of the changed element (the shot id for a frame)
 */
public record StoryboardChange(Long movieId, String entityType, String action, Long entityId) {

    public static final String MOVIE = "movie";
    public static final String SCENE = "scene";
    public static final String SHOT = "shot";
    public static final String FRAME = "frame";

    public static final String CREATED = "created";
    public static final String UPDATED = "updated";
    public static final String DELETED = "deleted";
}
