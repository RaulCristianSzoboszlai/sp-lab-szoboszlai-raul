package com.shotboard.persistence.mongo;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;

/**
 * Converts the models ({@link Movie}, {@link Scene}, {@link Shot}) to the MongoDB documents and back.
 * <p>
 * A model links to its parent by reference ({@code scene.getMovie()}); a document only keeps the parent's id
 * ({@code movieId}). The links between the models are rebuilt by {@link StoryboardAssembler}.
 */
public final class DocumentMapper {

    private DocumentMapper() {
    }

    public static MovieDocument toDocument(Movie movie) {
        MovieDocument document = new MovieDocument();
        document.setId(movie.getId());
        document.setTitle(movie.getTitle());
        document.setGenre(movie.getGenre());
        document.setDirector(movie.getDirector());
        document.setDescription(movie.getDescription());
        return document;
    }

    public static Movie toModel(MovieDocument document) {
        Movie movie = new Movie(document.getTitle());
        movie.setId(document.getId());
        movie.setGenre(document.getGenre());
        movie.setDirector(document.getDirector());
        movie.setDescription(document.getDescription());
        return movie;
    }

    /**
     * @throws IllegalStateException when the scene is not attached to a saved movie
     */
    public static SceneDocument toDocument(Scene scene) {
        SceneDocument document = new SceneDocument();
        document.setId(scene.getId());
        document.setMovieId(requireParentId(scene.getMovieId(), "scene", "movie"));
        document.setNumber(scene.getNumber());
        document.setTitle(scene.getTitle());
        document.setDescription(scene.getDescription());
        document.setTimeOfDay(scene.getTimeOfDay());
        return document;
    }

    /**
     * The scene without its movie: {@link StoryboardAssembler} adds it to the movie.
     */
    public static Scene toModel(SceneDocument document) {
        Scene scene = new Scene(document.getNumber(), document.getTitle());
        scene.setId(document.getId());
        scene.setDescription(document.getDescription());
        scene.setTimeOfDay(document.getTimeOfDay());
        return scene;
    }

    /**
     * @throws IllegalStateException when the shot is not attached to a saved scene
     */
    public static ShotDocument toDocument(Shot shot) {
        ShotDocument document = new ShotDocument();
        document.setId(shot.getId());
        document.setSceneId(requireParentId(shot.getSceneId(), "shot", "scene"));
        document.setNumber(shot.getNumber());
        document.setDescription(shot.getDescription());
        document.setDialogue(shot.getDialogue());
        document.setFrameImage(shot.getFrameImage());
        document.setCameraAngle(shot.getCameraAngle());
        document.setDurationSeconds(shot.getDurationSeconds());
        document.setLocation(shot.getLocation());
        return document;
    }

    /**
     * The shot without its scene: {@link StoryboardAssembler} adds it to the scene.
     */
    public static Shot toModel(ShotDocument document) {
        Shot shot = new Shot(document.getNumber(), document.getDescription(), document.getCameraAngle(),
                document.getDurationSeconds(), document.getLocation());
        shot.setId(document.getId());
        shot.setDialogue(document.getDialogue());
        shot.setFrameImage(document.getFrameImage());
        return shot;
    }

    private static Long requireParentId(Long parentId, String child, String parent) {
        if (parentId == null) {
            throw new IllegalStateException("A " + child + " can be saved only after its " + parent);
        }
        return parentId;
    }
}
