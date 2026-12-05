package com.shotboard.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.shotboard.visitor.StoryVisitor;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

/**
 * A continuous moment of the story in one place and time; child of a {@link Movie}.
 * <p>
 * Composite pattern - Composite participant: its children are the {@link Shot}s.
 * Visitor pattern - ConcreteElement participant.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"movie_id", "scene_number"}))
public class Scene implements StoryElement {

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

    // deleting a scene deletes its shots; a shot removed from the list is deleted (orphanRemoval)
    @OneToMany(mappedBy = "scene", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number ASC")
    @JsonIgnore // the full nested structure is served only by /api/movies/{id}/tree
    private List<Shot> shots = new ArrayList<>();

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

    public List<Shot> getShots() {
        return shots;
    }

    /**
     * Adds the shot to this scene, keeping both sides of the relationship in sync.
     */
    public void addShot(Shot shot) {
        shots.add(shot);
        shot.setScene(this);
    }

    public void removeShot(Shot shot) {
        shots.remove(shot);
    }

    @JsonProperty(value = "shotCount", access = JsonProperty.Access.READ_ONLY)
    public int getShotCount() {
        return shots.size();
    }

    /**
     * Label in the tree, e.g. "Scene 1: Train station (Night)"; the time of day is left out when unknown.
     */
    @Override
    @JsonIgnore
    public String getLabel() {
        String label = "Scene " + number + ": " + title;
        return timeOfDay == null ? label : label + " (" + timeOfDay.getLabel() + ")";
    }

    @Override
    @JsonIgnore
    public List<Shot> getChildren() {
        return shots;
    }

    @Override
    public void accept(StoryVisitor visitor) {
        visitor.visit(this);
        for (Shot shot : shots) {
            shot.accept(visitor);
        }
    }
}
