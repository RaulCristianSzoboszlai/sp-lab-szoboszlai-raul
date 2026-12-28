package com.shotboard.persistence.mongo;

import com.shotboard.models.TimeOfDay;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * How a {@link com.shotboard.models.Scene} is stored in MongoDB: one document in the {@code scenes} collection,
 * linked to its movie by {@code movieId}.
 * <p>
 * The unique index {@code {movieId, number}} replaces the unique constraint of the old SQL table: two scenes
 * of the same movie can never have the same number. It also serves the "scenes of a movie" query.
 */
@Document(collection = SceneDocument.COLLECTION)
@CompoundIndex(name = "movie_number", def = "{'movieId': 1, 'number': 1}", unique = true)
public class SceneDocument {

    public static final String COLLECTION = "scenes";

    @Id
    private Long id;

    private Long movieId;

    private Integer number;

    private String title;

    private String description;

    private TimeOfDay timeOfDay;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMovieId() {
        return movieId;
    }

    public void setMovieId(Long movieId) {
        this.movieId = movieId;
    }

    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TimeOfDay getTimeOfDay() {
        return timeOfDay;
    }

    public void setTimeOfDay(TimeOfDay timeOfDay) {
        this.timeOfDay = timeOfDay;
    }
}
