package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.persistence.ChildCrudRepository;
import com.shotboard.persistence.CrudRepository;
import org.springframework.stereotype.Component;

/**
 * Command pattern - Receiver side: shared context of the commands; stores the repositories
 * used to access the data layer, plus small helpers used by several commands.
 * <p>
 * Singleton Spring bean: the repositories are injected through the constructor (Dependency Injection)
 * and the context itself is injected into the controllers that build the commands.
 */
@Component
public class CommandContext {

    private final CrudRepository<Movie, Long> moviesRepository;
    private final ChildCrudRepository<Scene, Long> scenesRepository;

    public CommandContext(CrudRepository<Movie, Long> moviesRepository,
                          ChildCrudRepository<Scene, Long> scenesRepository) {
        this.moviesRepository = moviesRepository;
        this.scenesRepository = scenesRepository;
    }

    public CrudRepository<Movie, Long> getMoviesRepository() {
        return moviesRepository;
    }

    public ChildCrudRepository<Scene, Long> getScenesRepository() {
        return scenesRepository;
    }

    Movie requireMovie(Long id) {
        return moviesRepository.findById(id).orElseThrow(() -> NotFoundException.of("Movie", id));
    }

    Scene requireScene(Long id) {
        return scenesRepository.findById(id).orElseThrow(() -> NotFoundException.of("Scene", id));
    }

    /**
     * Trims the value; blank values become null.
     */
    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String requireText(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            throw new BadRequestException(field + " is required");
        }
        return cleaned;
    }

    static String maxLength(String value, int max, String field) {
        if (value != null && value.length() > max) {
            throw new BadRequestException(field + " must have at most " + max + " characters");
        }
        return value;
    }

    static int requirePositive(Integer value, String field) {
        if (value == null || value <= 0) {
            throw new BadRequestException(field + " must be a positive number");
        }
        return value;
    }
}
