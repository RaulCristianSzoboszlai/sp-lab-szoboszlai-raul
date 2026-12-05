package com.shotboard.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.shotboard.visitor.StoryVisitor;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Root of the storyboard tree: the whole film project (Movie -> Scene -> Shot).
 * <p>
 * Composite pattern - Composite participant (root): its children are the {@link Scene}s.
 * Visitor pattern - ConcreteElement participant.
 */
@Entity
public class Movie implements StoryElement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String genre;

    @Column(length = 2000)
    private String description;

    private String director;

    // deleting a movie deletes its scenes; a scene removed from the list is deleted (orphanRemoval)
    @OneToMany(mappedBy = "movie", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number ASC")
    @JsonIgnore // the full nested structure is served only by /api/movies/{id}/tree
    private List<Scene> scenes = new ArrayList<>();

    public Movie() {
    }

    public Movie(String title) {
        this.title = title;
    }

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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDirector() {
        return director;
    }

    public void setDirector(String director) {
        this.director = director;
    }

    public List<Scene> getScenes() {
        return scenes;
    }

    /**
     * Adds the scene to this movie, keeping both sides of the relationship in sync.
     */
    public void addScene(Scene scene) {
        scenes.add(scene);
        scene.setMovie(this);
    }

    public void removeScene(Scene scene) {
        scenes.remove(scene);
    }

    @JsonProperty(value = "sceneCount", access = JsonProperty.Access.READ_ONLY)
    public int getSceneCount() {
        return scenes.size();
    }

    /**
     * Label in the tree: the title, e.g. "The Last Train".
     */
    @Override
    @JsonIgnore
    public String getLabel() {
        return title;
    }

    @Override
    @JsonIgnore
    public List<Scene> getChildren() {
        return scenes;
    }

    @Override
    public void accept(StoryVisitor visitor) {
        visitor.visit(this);
        for (Scene scene : scenes) {
            scene.accept(visitor);
        }
    }
}
