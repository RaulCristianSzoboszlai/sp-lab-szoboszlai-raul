package com.shotboard.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

/**
 * A continuous moment of the story in one place and time; child of a {@link Movie}.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"movie_id", "scene_number"}))
public class Scene {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // position of the scene in the movie (Scene 1, Scene 2, ...); unique per movie
    @Column(name = "scene_number", nullable = false)
    private Integer number;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    private TimeOfDay timeOfDay;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id", nullable = false)
    @JsonIgnore // back-reference: the JSON exposes only movieId, avoiding Movie <-> Scene recursion
    private Movie movie;

    public Scene() {
    }

    public Scene(Integer number, String title) {
        this.number = number;
        this.title = title;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Movie getMovie() {
        return movie;
    }

    public void setMovie(Movie movie) {
        this.movie = movie;
    }

    @JsonProperty(value = "movieId", access = JsonProperty.Access.READ_ONLY)
    public Long getMovieId() {
        return movie == null ? null : movie.getId();
    }
}
