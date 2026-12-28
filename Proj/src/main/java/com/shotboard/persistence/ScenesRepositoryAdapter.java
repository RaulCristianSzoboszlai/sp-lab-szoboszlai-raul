package com.shotboard.persistence;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.mongo.DocumentMapper;
import com.shotboard.persistence.mongo.MongoScenesRepository;
import com.shotboard.persistence.mongo.MongoShotsRepository;
import com.shotboard.persistence.mongo.SceneDocument;
import com.shotboard.persistence.mongo.SequenceGenerator;
import com.shotboard.persistence.mongo.StoryboardAssembler;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data MongoDB {@link MongoScenesRepository}
 * to our {@link ChildCrudRepository} interface (the parent of a scene is its movie).
 * <p>
 * It also does what the JPA cascade used to do: saving a new scene saves its new shots, and deleting a scene
 * deletes its shots.
 */
@Component
public class ScenesRepositoryAdapter implements ChildCrudRepository<Scene, Long> {

    private final MongoScenesRepository scenesRepository;
    private final MongoShotsRepository shotsRepository;
    private final SequenceGenerator sequenceGenerator;
    private final StoryboardAssembler assembler;
    private final ShotsRepositoryAdapter shotsAdapter;

    public ScenesRepositoryAdapter(MongoScenesRepository scenesRepository, MongoShotsRepository shotsRepository,
                                   SequenceGenerator sequenceGenerator, StoryboardAssembler assembler,
                                   ShotsRepositoryAdapter shotsAdapter) {
        this.scenesRepository = scenesRepository;
        this.shotsRepository = shotsRepository;
        this.sequenceGenerator = sequenceGenerator;
        this.assembler = assembler;
        this.shotsAdapter = shotsAdapter;
    }

    @Override
    public List<Scene> findAll() {
        return assembler.loadAllMovies().stream()
                .flatMap(movie -> movie.getScenes().stream())
                .sorted(Comparator.comparing(Scene::getId))
                .toList();
    }

    @Override
    public Optional<Scene> findById(Long id) {
        return assembler.loadScene(id);
    }

    /**
     * Inserts a new scene (it gets the next id) or replaces the document of an existing one, then inserts the
     * shots of the scene that are not saved yet. The scene must belong to a saved movie.
     */
    @Override
    public Scene save(Scene scene) {
        if (scene.getId() == null) {
            scene.setId(sequenceGenerator.next(SceneDocument.COLLECTION));
            scenesRepository.insert(DocumentMapper.toDocument(scene));
        } else {
            scenesRepository.save(DocumentMapper.toDocument(scene));
        }
        for (Shot shot : scene.getShots()) {
            if (shot.getId() == null) {
                shotsAdapter.save(shot);
            }
        }
        return scene;
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    /**
     * Deletes the scene, then its shots. The scene goes first: if the second step fails, the shots left behind
     * are unreachable (their scene no longer exists), so the API never shows half of a scene.
     */
    @Override
    public void deleteById(Long id) {
        scenesRepository.deleteById(id);
        shotsRepository.deleteBySceneId(id);
    }

    @Override
    public List<Scene> findAllByParentId(Long movieId) {
        return assembler.loadMovie(movieId).map(Movie::getScenes).map(ArrayList::new).orElseGet(ArrayList::new);
    }
}
