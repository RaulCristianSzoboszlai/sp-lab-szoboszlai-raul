package com.shotboard.persistence;

import com.shotboard.models.Scene;
import com.shotboard.models.Shot;
import com.shotboard.persistence.mongo.DocumentMapper;
import com.shotboard.persistence.mongo.MongoShotsRepository;
import com.shotboard.persistence.mongo.SequenceGenerator;
import com.shotboard.persistence.mongo.ShotDocument;
import com.shotboard.persistence.mongo.StoryboardAssembler;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data MongoDB {@link MongoShotsRepository}
 * to our {@link ChildCrudRepository} interface (the parent of a shot is its scene).
 * <p>
 * The shots it returns are linked to their scene and movie ({@code shot.getScene()}, {@code shot.getCode()}),
 * see {@link StoryboardAssembler}.
 */
@Component
public class ShotsRepositoryAdapter implements ChildCrudRepository<Shot, Long> {

    private final MongoShotsRepository shotsRepository;
    private final SequenceGenerator sequenceGenerator;
    private final StoryboardAssembler assembler;

    public ShotsRepositoryAdapter(MongoShotsRepository shotsRepository, SequenceGenerator sequenceGenerator,
                                  StoryboardAssembler assembler) {
        this.shotsRepository = shotsRepository;
        this.sequenceGenerator = sequenceGenerator;
        this.assembler = assembler;
    }

    @Override
    public List<Shot> findAll() {
        return assembler.loadAllMovies().stream()
                .flatMap(movie -> movie.getScenes().stream())
                .flatMap(scene -> scene.getShots().stream())
                .sorted(Comparator.comparing(Shot::getId))
                .toList();
    }

    @Override
    public Optional<Shot> findById(Long id) {
        return assembler.loadShot(id);
    }

    /**
     * Inserts a new shot (it gets the next id) or replaces the document of an existing one.
     * The shot must belong to a saved scene.
     */
    @Override
    public Shot save(Shot shot) {
        if (shot.getId() == null) {
            shot.setId(sequenceGenerator.next(ShotDocument.COLLECTION));
            shotsRepository.insert(DocumentMapper.toDocument(shot));
        } else {
            shotsRepository.save(DocumentMapper.toDocument(shot));
        }
        return shot;
    }

    @Override
    public boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    @Override
    public void deleteById(Long id) {
        shotsRepository.deleteById(id);
    }

    @Override
    public List<Shot> findAllByParentId(Long sceneId) {
        return assembler.loadScene(sceneId).map(Scene::getShots).map(ArrayList::new).orElseGet(ArrayList::new);
    }
}
