package com.shotboard.persistence.mongo;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.models.StoryElement;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Loads movies from MongoDB together with their scenes and shots and links the objects into the tree
 * Movie -> Scene -> Shot ({@code movie.addScene}, {@code scene.addShot}).
 * <p>
 * The objects returned therefore behave exactly like the ones JPA used to load: {@code scene.getMovie()},
 * {@code shot.getScene()}, {@code getSceneCount()}, {@code getShotCount()} and {@code shot.getCode()} all work,
 * so the commands, the visitors and the JSON stay unchanged.
 * <p>
 * Loading a list of movies costs three queries whatever its size: the movies, the scenes of all of them
 * ({@code $in}) and the shots of all those scenes ({@code $in}).
 */
@Component
public class StoryboardAssembler {

    private final MongoMoviesRepository movies;
    private final MongoScenesRepository scenes;
    private final MongoShotsRepository shots;

    public StoryboardAssembler(MongoMoviesRepository movies, MongoScenesRepository scenes, MongoShotsRepository shots) {
        this.movies = movies;
        this.scenes = scenes;
        this.shots = shots;
    }

    /**
     * Every movie, ordered by id (the order in which they were created).
     */
    public List<Movie> loadAllMovies() {
        return assemble(movies.findAll(Sort.by("id")));
    }

    public Optional<Movie> loadMovie(Long movieId) {
        return movies.findById(movieId).map(document -> assemble(List.of(document)).getFirst());
    }

    /**
     * The scene, inside the full tree of its movie. Empty when the scene or its movie does not exist.
     */
    public Optional<Scene> loadScene(Long sceneId) {
        return scenes.findById(sceneId)
                .flatMap(document -> loadMovie(document.getMovieId()))
                .flatMap(movie -> child(movie.getScenes(), sceneId));
    }

    /**
     * The shot, inside the full tree of its movie. Empty when the shot, its scene or its movie does not exist.
     */
    public Optional<Shot> loadShot(Long shotId) {
        return shots.findById(shotId)
                .flatMap(document -> loadScene(document.getSceneId()))
                .flatMap(scene -> child(scene.getShots(), shotId));
    }

    private List<Movie> assemble(List<MovieDocument> movieDocuments) {
        Map<Long, Movie> moviesById = new LinkedHashMap<>();
        movieDocuments.forEach(document -> moviesById.put(document.getId(), DocumentMapper.toModel(document)));
        if (moviesById.isEmpty()) {
            return List.of();
        }

        Map<Long, Scene> scenesById = new HashMap<>();
        for (SceneDocument document : scenes.findByMovieIdInOrderByNumberAsc(moviesById.keySet())) {
            Scene scene = DocumentMapper.toModel(document);
            moviesById.get(document.getMovieId()).addScene(scene);
            scenesById.put(scene.getId(), scene);
        }
        if (!scenesById.isEmpty()) {
            for (ShotDocument document : shots.findBySceneIdInOrderByNumberAsc(scenesById.keySet())) {
                scenesById.get(document.getSceneId()).addShot(DocumentMapper.toModel(document));
            }
        }
        return new ArrayList<>(moviesById.values());
    }

    private static <T extends StoryElement> Optional<T> child(List<T> children, Long id) {
        return children.stream().filter(child -> Objects.equals(child.getId(), id)).findFirst();
    }
}
