package com.shotboard.persistence;

import com.shotboard.models.Scene;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data JPA {@link ScenesRepository}
 * to our {@link ChildCrudRepository} interface (the parent of a scene is its movie).
 */
@Component
public class ScenesRepositoryAdapter implements ChildCrudRepository<Scene, Long> {

    private final ScenesRepository scenesRepository;

    public ScenesRepositoryAdapter(ScenesRepository scenesRepository) {
        this.scenesRepository = scenesRepository;
    }

    @Override
    public List<Scene> findAll() {
        return scenesRepository.findAll();
    }

    @Override
    public Optional<Scene> findById(Long id) {
        return scenesRepository.findById(id);
    }

    @Override
    public Scene save(Scene scene) {
        return scenesRepository.save(scene);
    }

    @Override
    public boolean existsById(Long id) {
        return scenesRepository.existsById(id);
    }

    @Override
    public void deleteById(Long id) {
        scenesRepository.deleteById(id);
    }

    @Override
    public List<Scene> findAllByParentId(Long movieId) {
        return scenesRepository.findScenesOfMovie(movieId);
    }
}
