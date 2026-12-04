package com.shotboard.persistence;

import com.shotboard.models.Shot;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data JPA {@link ShotsRepository}
 * to our {@link ChildCrudRepository} interface (the parent of a shot is its scene).
 */
@Component
public class ShotsRepositoryAdapter implements ChildCrudRepository<Shot, Long> {

    private final ShotsRepository shotsRepository;

    public ShotsRepositoryAdapter(ShotsRepository shotsRepository) {
        this.shotsRepository = shotsRepository;
    }

    @Override
    public List<Shot> findAll() {
        return shotsRepository.findAll();
    }

    @Override
    public Optional<Shot> findById(Long id) {
        return shotsRepository.findById(id);
    }

    @Override
    public Shot save(Shot shot) {
        return shotsRepository.save(shot);
    }

    @Override
    public boolean existsById(Long id) {
        return shotsRepository.existsById(id);
    }

    @Override
    public void deleteById(Long id) {
        shotsRepository.deleteById(id);
    }

    @Override
    public List<Shot> findAllByParentId(Long sceneId) {
        return shotsRepository.findShotsOfScene(sceneId);
    }
}
