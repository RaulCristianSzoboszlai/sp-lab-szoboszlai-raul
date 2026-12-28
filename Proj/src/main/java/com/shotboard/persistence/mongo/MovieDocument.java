package com.shotboard.persistence.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * How a {@link com.shotboard.models.Movie} is stored in MongoDB: one document in the {@code movies} collection.
 * The scenes are not embedded: they are separate documents that point to the movie by {@code movieId},
 * because the API addresses scenes and shots directly by their id.
 */
@Document(collection = MovieDocument.COLLECTION)
public class MovieDocument {

    public static final String COLLECTION = "movies";

    // numeric id from the "counters" collection, so the REST API keeps its ids (/api/movies/1)
    @Id
    private Long id;

    private String title;

    private String genre;

    private String director;

    private String description;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public String getDirector() {
        return director;
    }

    public void setDirector(String director) {
        this.director = director;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
